package io.github.brainage04.brainagehud.checks;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.ReflectionHelper;
import io.github.brainage04.brainagehud.forge1710.Client;
import io.github.brainage04.brainagehud.legacy.ElementChecks;
import io.github.brainage04.brainagehud.legacy.LegacyHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldSettings$GameType;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.ClientCommandHandler;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.Display;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Locale;

/** Separate Forge mod loaded only in the throwaway Xvfb client. No renderer or synthetic HUD. */
@Mod(modid = "brainagehudchecks", name = "BrainageHUD client checks", version = "1", dependencies = "required-after:brainagehud")
public final class MovementChecks {
    private static final String[] SCENES = {"standing", "walking", "sprinting", "sneaking", "sprint-toggled", "sneak-toggled"};
    private final Minecraft mc = Minecraft.getMinecraft();
    private final StringBuilder timeline = new StringBuilder("tick\tepoch_ms\tevent\tx\ty\tz\tyaw\tpitch\n");
    private int ticks, scene, matched, elapsed;
    private boolean launched, ready, done;
    private final boolean capture = System.getenv("BRAINAGEHUD_MOVEMENT_DIR") != null;
    private volatile ElementChecks elements;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (!Boolean.getBoolean("brainagehud.checks")) throw new IllegalStateException("Launch via runClientChecks only");
        FMLCommonHandler.instance().bus().register(this);
    }

    @SubscribeEvent
    public void playerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof EntityPlayerMP && elements != null) {
            elements.serverTick((EntityPlayerMP) event.player);
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) throws IOException, InterruptedException {
        if (event.phase != TickEvent.Phase.END || done) return;
        if (!launched && mc.currentScreen instanceof GuiMainMenu) {
            launched = true;
            if (capture) {
                ElementChecks.prepareCapture(mc);
                mc.gameSettings.clouds = false;
            }
            WorldSettings settings = new WorldSettings(1L, WorldSettings$GameType.SURVIVAL, false, false, WorldType.FLAT)
                    .setWorldName("2;7,2x3,2;1;").enableCommands();
            mc.launchIntegratedServer("HudChecks", "HudChecks", settings);
            return;
        }
        EntityClientPlayerMP player = mc.thePlayer;
        if (player == null) return;
        if (++ticks == 1) {
            require(mc.isSingleplayer(), "Expected a private integrated server");
            if (capture) player.sendChatMessage("/difficulty peaceful");
            player.sendChatMessage("/gamerule doMobSpawning false");
            player.sendChatMessage("/gamerule doDaylightCycle false");
            player.sendChatMessage("/time set 6000");
            player.sendChatMessage("/weather clear 1000");
            player.sendChatMessage("/tp HudCheck 0.5 4 0.5");
        }
        // Xvfb has no window manager. LWJGL sees X focus on the next Display.update().
        if (ticks == 20 && !Display.isActive()) {
            keys("search", "--onlyvisible", "--name", "Minecraft", "windowfocus", "--sync");
        }
        if (ticks < 60) return;
        if (!ready) {
            require(Math.abs(player.posX - 0.5) < 0.01 && Math.abs(player.posZ - 0.5) < 0.01
                    && Math.abs(player.boundingBox.minY - 4) < 0.01, "Incorrect flat world spawn");
            require(mc.theWorld.getBiomeGenForCoords(0, 0).biomeName.equals("Plains"), "Expected Plains");
            require(mc.theWorld.getBlock(0, 0, 0) == Blocks.bedrock && mc.theWorld.getBlock(0, 1, 0) == Blocks.dirt
                    && mc.theWorld.getBlock(0, 2, 0) == Blocks.dirt && mc.theWorld.getBlock(0, 3, 0) == Blocks.grass,
                    "Expected classic superflat layers");
            require(mc.displayWidth == 1920 && mc.displayHeight == 1080
                    && new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaledWidth() == 640,
                    "Expected 1920x1080 at GUI scale 3");
            require(Display.isActive(), "Minecraft did not receive X focus");
            mc.setIngameFocus();
            player.rotationYaw = player.prevRotationYaw = 0;
            player.rotationPitch = player.prevRotationPitch = 12;
            mc.ingameGUI.getChatGUI().clearChatMessages();
            mc.guiAchievement.clearAchievements();
            record("hold-mode");
            ready = true;
        }
        if (scene == 6 && elements != null && !elements.tick()) return;
        require(++elapsed <= 120, "Timed out at step " + scene + ", screen=" + mc.currentScreen
                + ", sprint=" + player.isSprinting() + ", sneak=" + player.isSneaking()
                + ", forward=" + player.movementInput.moveForward + ", focused=" + mc.inGameHasFocus);
        if (scene < SCENES.length) {
            if (scene == 3 && elapsed == 1) keys("keyup", "w");
            if (scene == 3 && elapsed == 6) keys("keydown", "Shift_L");
            if (scene == 4 && elapsed == 1) record("toggle-mode");
            if (scene == 4 && elapsed == 6) keys("keydown", "Control_R");
            if (scene == 4 && elapsed == 7) keys("keyup", "Control_R");
            if (scene == 4 && elapsed == 11) keys("keydown", "w");
            if (scene == 5 && elapsed == 1) keys("keydown", "Control_R");
            if (scene == 5 && elapsed == 5) keys("keyup", "Control_R");
            if (scene == 5 && elapsed == 6) keys("keydown", "Shift_R");
            if (scene == 5 && elapsed == 7) keys("keyup", "Shift_R");
            if (stateMatches(player)) matched++; else matched = 0;
        } else if (scene == 6 && elapsed >= 4) {
            require(!player.isSneaking(), "Toggling sneak off did not release the key");
            if (capture && elements == null) {
                Client client = ReflectionHelper.getPrivateValue(Client.class, null, "instance");
                LegacyHud hud = ReflectionHelper.getPrivateValue(Client.class, client, "hud");
                elements = new ElementChecks(hud, this::keys, this::save,
                        (world, x, y, z, block) -> world.setBlock(x, y, z, block));
                return;
            }
            command("/waypoints add Check 1 4 14");
            command("/getenchants minecraft:diamond_pickaxe");
            command("/getenchantinfo fortune");
            command("/fullbright 1");
            next();
        } else if (scene == 7 && elapsed >= 6) {
            require(mc.theWorld.provider.lightBrightnessTable[0] == 1, "Fullbright was not applied");
            require(waypoints().contains("Check"), "Waypoint missing from save");
            command("/waypoints remove Check");
            command("/fullbright 0");
            mc.ingameGUI.getChatGUI().clearChatMessages();
            keys("key", "KP_Add");
            next();
        } else if (scene == 8 && mc.currentScreen != null && elapsed >= 5) {
            require(!waypoints().contains("\"Check\""), "Waypoint survived deletion");
            require(mc.theWorld.provider.lightBrightnessTable[0] < 1, "Vanilla lighting was not restored");
            require(mc.currentScreen.getClass().getName().contains("brainagehud"), "HUD editor not opened");
            keys("key", "Escape");
            next();
        } else if (scene == 9 && mc.currentScreen == null && elapsed >= 6) {
            keys("key", "KP_Subtract");
            next();
        } else if ((scene == 10 || scene == 12) && mc.currentScreen != null && elapsed >= 6) {
            require(mc.currentScreen.getClass().getName().contains("brainagehud"), "Wrong screen");
            keys("key", "Escape");
            next();
        } else if (scene == 11 && mc.currentScreen == null && elapsed >= 6) {
            keys("key", "u");
            next();
        } else if (scene == 13 && mc.currentScreen == null) {
            done = true;
            Files.write(new File(mc.mcDataDir, "screenshots/events.tsv").toPath(),
                    timeline.toString().getBytes(StandardCharsets.UTF_8));
            Files.write(new File(mc.mcDataDir, "result.txt").toPath(),
                    ("PASS Forge 1.7.10 / Java " + System.getProperty("java.version") + "\n")
                            .getBytes(StandardCharsets.UTF_8));
            mc.shutdown();
        }
    }

    private String waypoints() throws IOException {
        return new String(Files.readAllBytes(new File(mc.mcDataDir, "config/brainagehud/waypoints.json").toPath()),
                StandardCharsets.UTF_8);
    }

    private void command(String command) {
        require(ClientCommandHandler.instance.executeCommand(mc.thePlayer, command) == 1, "Failed: " + command);
    }

    private boolean stateMatches(EntityClientPlayerMP player) {
        boolean forward = scene == 1 || scene == 2 || scene == 4;
        return mc.currentScreen == null && mc.inGameHasFocus
                && (player.movementInput.moveForward > 0) == forward
                && player.isSprinting() == (scene == 2 || scene == 4)
                && player.isSneaking() == (scene == 3 || scene == 5)
                && Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) == (scene == 2)
                && Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) == (scene == 3)
                && !Keyboard.isKeyDown(Keyboard.KEY_RCONTROL) && !Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
    }

    @SubscribeEvent
    public void frame(TickEvent.RenderTickEvent event) throws IOException, InterruptedException {
        if (event.phase != TickEvent.Phase.END || !ready || done) return;
        if (scene == 6 && elements != null) elements.rendered();
        if (scene >= 8 && elapsed >= 3 && mc.currentScreen != null) {
            if (scene == 8) save("editor");
            if (scene == 10) save("settings");
            if (scene == 12) save("waypoints");
        }
        if (matched < 10) return;
        save(SCENES[scene]);
        switch (scene) {
            case 0: keys("keydown", "w"); break;
            case 1: keys("keydown", "Control_L"); break;
            case 2: keys("keyup", "Control_L"); break;
            case 3: keys("keyup", "Shift_L"); break;
            case 4: keys("keyup", "w"); break;
            case 5: keys("key", "Shift_R"); break;
        }
        next();
    }

    private void save(String name) {
        File image = new File(mc.mcDataDir, "screenshots/" + name + ".png");
        if (image.isFile()) return;
        ScreenShotHelper.saveScreenshot(mc.mcDataDir, image.getName(), mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        require(image.isFile(), "Screenshot failed for " + name);
        record(name);
    }

    private void next() {
        scene++;
        matched = elapsed = 0;
    }

    private void keys(String... arguments) throws IOException, InterruptedException {
        String[] command = new String[arguments.length + 1];
        command[0] = "xdotool";
        System.arraycopy(arguments, 0, command, 1, arguments.length);
        if (ready) record(String.join(" ", arguments));
        require(new ProcessBuilder(command).inheritIO().start().waitFor() == 0, "Failed: " + Arrays.toString(command));
    }

    private void record(String message) {
        EntityClientPlayerMP p = mc.thePlayer;
        String line = String.format(Locale.ROOT, "%d\t%d\t%s\t%.3f\t%.3f\t%.3f\t%.1f\t%.1f",
                ticks - 60, System.currentTimeMillis(), message, p.posX, p.boundingBox.minY, p.posZ,
                p.rotationYaw, p.rotationPitch);
        timeline.append(line).append('\n');
        System.out.println(line);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
