package io.github.brainage04.brainagehud.legacy;

import static io.github.brainage04.brainagehud.legacy.ClientChecks.*;
import static io.github.brainage04.brainagehud.shared.EnumMovementState.*;

import io.github.brainage04.brainagehud.shared.EnumMovementState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import org.lwjgl.input.Keyboard;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;

/** Wait for actual movement and a stable rendered frame, never set player or binding flags. */
final class MovementChecks {
    private static final String[] SCENES = {"standing", "walking", "sprinting", "sneaking", "sprint-toggled", "sneak-toggled"};
    private static final EnumMovementState[] STATES = {STANDING, WALKING, SPRINTING, SNEAKING, SPRINT_TOGGLED, SNEAK_TOGGLED};
    private final Minecraft mc = Minecraft.getMinecraft();
    private final LegacyHud hud;
    private final Panel movement;
    private final StringBuilder timeline = new StringBuilder("tick\tepoch_ms\tevent\tx\ty\tz\tyaw\tpitch\n");
    private int ticks, scene, matched, elapsed;

    MovementChecks(LegacyHud hud) {
        this.hud = hud;
        movement = panel(hud, "toggleSprint");
        Panel position = panel(hud, "position"), performance = panel(hud, "performance"), network = panel(hud, "network");
        Panel date = panel(hud, "dateTime"), keys = panel(hud, "keystrokes");
        require(position.visible() && position.left == 5 && position.top == 5 && performance.visible()
                && performance.top == position.top + position.height && network.visible()
                && network.top == performance.top + performance.height, "Broken linked default column");
        require(date.visible() && keys.visible() && date.left + date.width == keys.left && date.top == keys.top,
                "Date and keystrokes are not linked");
        require(movement.colour == 0xffffffff && movement.padding == 2, "Expected fresh movement presentation");
        record("hold-mode");
    }

    boolean tick() throws IOException, InterruptedException {
        ticks++;
        EntityPlayerSP p = mc.thePlayer;
        require(++elapsed <= 120, "Movement timeout at " + scene + ": " + hud.movement() + ", screen=" + mc.currentScreen
                + ", forward=" + p.movementInput.moveForward + ", focused=" + mc.inGameHasFocus);
        if (scene == SCENES.length) {
            if (elapsed < 4) return false;
            require(!p.isSneaking() && !hud.sneakToggled() && !hud.sprintToggled(), "Toggle release failed");
            return true;
        }
        if (scene == 3 && elapsed == 1) key("keyup", "w");
        if (scene == 3 && elapsed == 6) key("keydown", "Shift_L");
        if (scene == 4 && elapsed == 1) record("toggle-mode");
        if (scene == 4 && elapsed == 6) key("keydown", "Control_R");
        if (scene == 4 && elapsed == 7) key("keyup", "Control_R");
        if (scene == 4 && elapsed == 11) {
            require(hud.sprintToggled() && hud.movement() == STANDING, "Sprint latch moved an idle player");
            key("keydown", "w");
        }
        if (scene == 5 && elapsed == 1) key("keydown", "Control_R");
        if (scene == 5 && elapsed == 5) key("keyup", "Control_R");
        if (scene == 5 && elapsed == 6) key("keydown", "Shift_R");
        if (scene == 5 && elapsed == 7) key("keyup", "Shift_R");
        boolean forward = scene == 1 || scene == 2 || scene == 4;
        boolean stable = mc.currentScreen == null && mc.inGameHasFocus && hud.movement() == STATES[scene]
                && (p.movementInput.moveForward > 0) == forward && Keyboard.isKeyDown(Keyboard.KEY_W) == forward
                && p.isSprinting() == (scene == 2 || scene == 4) && p.isSneaking() == (scene == 3 || scene == 5)
                && Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) == (scene == 2)
                && Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) == (scene == 3)
                && !Keyboard.isKeyDown(Keyboard.KEY_RCONTROL) && !Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
        matched = stable ? matched + 1 : 0;
        return false;
    }

    void rendered() throws IOException, InterruptedException {
        if (matched < 10) return;
        String name = SCENES[scene];
        EntityPlayerSP p = mc.thePlayer;
        if (scene == 0) require(p.posX == 0.5 && p.posY == 4 && p.posZ == 0.5 && p.rotationYaw == 0 && p.rotationPitch == 12,
                "Incorrect capture origin: " + p.getPosition() + " yaw=" + p.rotationYaw + " pitch=" + p.rotationPitch);
        if (scene == 1) require(p.posZ > 0.5, "Walking did not move the player");
        require(movement.visible() && movement.left == 5 && movement.top + movement.height == 355, "Wrong movement bounds");
        String label = movement.last().value;
        require(label.equals(STATES[scene].label()), name + ": " + label);
        int width = mc.fontRendererObj.getStringWidth(label);
        for (char glyph : label.toCharArray()) if (glyph == '(' || glyph == ')') width--;
        require(movement.width == width + 7, name + " panel width: " + movement.width + ", expected " + (width + 7));
        shot(name);
        record(name);
        switch (scene++) {
            case 0: key("keydown", "w"); break;
            case 1: key("keydown", "Control_L"); break;
            case 2: key("keyup", "Control_L"); break;
            case 3: key("keyup", "Shift_L"); break;
            case 4: key("keyup", "w"); break;
            case 5: key("key", "Shift_R"); break;
            default: throw new AssertionError(name);
        }
        matched = elapsed = 0;
    }

    boolean tickElements(ElementChecks elements) throws IOException {
        ticks++;
        if (!elements.tick()) return false;
        Files.write(new File(mc.mcDataDir, "screenshots/events.tsv").toPath(), timeline.toString().getBytes(StandardCharsets.UTF_8));
        return true;
    }

    void capture(String name) throws IOException {
        shot(name);
        record(name);
    }

    void key(String action, String symbol) throws IOException, InterruptedException {
        record(action + " " + symbol);
        keys(action, symbol);
    }

    private void record(String event) {
        EntityPlayerSP p = mc.thePlayer;
        String line = String.format(Locale.ROOT, "%d\t%d\t%s\t%.3f\t%.3f\t%.3f\t%.1f\t%.1f",
                ticks, System.currentTimeMillis(), event, p.posX, p.posY, p.posZ, p.rotationYaw, p.rotationPitch);
        timeline.append(line).append('\n');
        System.out.println(line);
    }
}
