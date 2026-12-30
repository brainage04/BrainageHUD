package io.github.brainage04.brainagehud.legacy;

import static io.github.brainage04.brainagehud.legacy.ClientChecks.*;

import io.github.brainage04.brainagehud.forge189.ConfigFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.BlockPos;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import org.lwjgl.input.Keyboard;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

/** Regression fixtures run in the imported world, never in the clean movement capture. */
final class ClientRegressions {
    private enum Step { ARMOUR, EQUIPMENT, FISHING, DISABLED, NEGATIVE, SETTINGS, BACK, AIM, CACHED, SECOND }
    private static final int[][] FISHING = {{0, 0, 85, 5, 10}, {1, 0, 87, 6, 7}, {3, 0, 90, 8, 2}, {3, 3, 95, 5, 0}};
    private int fishing;
    private final Minecraft mc = Minecraft.getMinecraft();
    private final ClientChecks checks;
    private final LegacyHud hud;
    private final Panel movement, reach;
    private final Field lines;
    private float[] light, original;
    private Step step;
    private int ticks, frames;
    boolean second;

    ClientRegressions(ClientChecks checks, LegacyHud hud) throws ReflectiveOperationException {
        this.checks = checks;
        this.hud = hud;
        movement = panel(hud, "toggleSprint");
        reach = panel(hud, "reach");
        lines = GuiNewChat.class.getDeclaredField("chatLines");
        lines.setAccessible(true);
        Panel network = panel(hud, "network");
        require(panel(hud, "position").core.get("x").getAsInt() == 25 && network.on("showPing") && !network.on("showTps")
                && hud.settings.renderer.get("textColour").getAsInt() == 0x55ffff, "Lost ToggleSprint settings");
        checks.pass("ToggleSprint 1.2.3 settings loaded in game");
    }

    void start(boolean second) throws Exception {
        this.second = second;
        if (second) {
            require(hud.waypoints.find("First World") == null && hud.waypoints.find("Old base") == null,
                    "Other world's waypoints are visible");
            checks.pass("Joining a second world hides the first world's waypoints");
            enter(Step.SECOND);
            return;
        }
        light = mc.theWorld.provider.getLightBrightnessTable();
        original = light.clone();
        require(hud.waypoints.find("Old base").z == -32, "Lost imported waypoint");
        command("/waypoints add \"Client Base\" 12 64 -7");
        Waypoints.Point base = hud.waypoints.find("Client Base");
        require(base.x == 12 && base.y == 64 && base.z == -7, "Wrong waypoint coordinates");
        command("/waypoints remove \"Client Base\"");
        require(hud.waypoints.find("Client Base") == null, "Deleted point survived");
        command("/waypoints add \"First World\" 1 4 14");
        command("/waypoints list", "First World", "Old base");
        checks.pass("Imported Old base and quoted waypoint commands");
        command("/fullbright 0.75");
        command("/fullbright NaN");
        require(hud.fullbright() == 0.75f && new LegacyHud(new File(mc.mcDataDir, "config")).fullbright() == 0.75f,
                "NaN replaced the saved fullbright amount");
        command("/getenchants minecraft:diamond_pickaxe", "Fortune", "Silk Touch", " / ");
        command("/getenchantinfo fortune", "minecraft:fortune", "max level 3", "Silk Touch");
        command("/getenchantinfo PROTECTION", "minecraft:protection");
        command("/getenchantinfo protect", "Fire Protection", "Blast Protection");
        command("/getenchantinfo nonexistent_enchantment", "Unknown enchantment");
        command("/blacklistedenchants add minecraft:fortune");
        command("/blacklistedenchants query", "minecraft:fortune");
        require(hud.blacklisted("fortune") && !command("/getenchants minecraft:diamond_pickaxe", "Silk Touch").contains("Fortune"),
                "Blacklisted enchantment offered");
        command("/blacklistedenchants remove fortune");
        require(!hud.blacklisted("fortune"), "Blacklist removal failed");
        checks.pass("Enchant commands: exact, partial, unknown, alternatives and blacklist");
        input();
        mc.thePlayer.inventory.armorInventory[0] = new ItemStack(Items.diamond_boots, 1, 12);
        enter(Step.ARMOUR);
    }

    private void enter(Step next) {
        step = next;
        frames = ticks = 0;
    }

    void rendered() throws IOException {
        frames++;
        if (step == Step.EQUIPMENT && frames == 3) shot("imported");
    }

    boolean tick() throws Exception {
        if (++ticks < 8 || frames < 3) return false;
        switch (step) {
            case ARMOUR:
                require(light[0] == 0.75f && light[15] == 1, "Partial fullbright did not apply");
                KeyBinding stats = binding("Inventory Stats");
                int old = stats.getKeyCode();
                try {
                    stats.setKeyCode(Keyboard.KEY_F12);
                    KeyBinding.resetKeyBindingArrayAndHash();
                    mc.ingameGUI.getChatGUI().clearChatMessages();
                    press(stats);
                    String output = chat();
                    require(output.contains("Feet: 1 × Diamond Boots") && output.contains("minecraft:diamond_boots")
                            && output.contains("Damage:12"), "Inventory Stats ignored equipped armour: " + output);
                } finally {
                    stats.setKeyCode(old);
                    KeyBinding.resetKeyBindingArrayAndHash();
                }
                InventoryPlayer inventory = mc.thePlayer.inventory;
                ItemStack pick = new ItemStack(Items.diamond_pickaxe, 1, 74);
                pick.addEnchantment(Enchantment.silkTouch, 1);
                inventory.mainInventory[inventory.currentItem] = pick;
                inventory.mainInventory[10] = new ItemStack(Items.apple, 3);
                inventory.mainInventory[11] = new ItemStack(Items.apple, 5);
                inventory.mainInventory[12] = new ItemStack(Items.snowball, 4);
                mc.thePlayer.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, 1300, 1));
                command("/fullbright 1");
                mc.ingameGUI.getChatGUI().clearChatMessages();
                enter(Step.EQUIPMENT);
                break;
            case EQUIPMENT:
                require(movement.visible() && movement.width > 0 && movement.colour == 0xff55ffff, "Imported overlay missing");
                require(hud.frame.equipment.size() == 2 && panel(hud, "armourInfo").visible(), "Held item or armour missing");
                HudFrame.Count apples = hud.frame.inventory.get("Apple");
                require(apples.food && apples.total == 8 && apples.slots.equals(Arrays.asList(3, 5))
                        && panel(hud, "food").visible() && panel(hud, "projectile").visible(), "Food/projectile tracking");
                Panel effects = panel(hud, "statusEffect");
                require(effects.visible() && effects.last().value.equals("Speed II")
                        && effects.last().duration != null && !effects.last().duration.isEmpty()
                        && effects.last().effect == Potion.moveSpeed.getStatusIconIndex(),
                        "Status effect level, duration or icon missing");
                require(hud.frame.enchants.containsKey("minecraft:silk_touch") && hud.frame.available.containsKey("minecraft:efficiency")
                        && !hud.frame.available.containsKey("minecraft:fortune"), "Silk Touch must exclude Fortune, not Efficiency");
                checks.pass("Live armour-only inventory, food stacks, projectiles, effects, held equipment and enchant conflicts");
                checkBright();
                mc.thePlayer.fishEntity = new EntityFishHook(mc.theWorld, mc.thePlayer);
                BlockPos pool = new BlockPos(mc.thePlayer).add(3, 0, 0);
                mc.theWorld.setBlockState(pool, Blocks.water.getDefaultState());
                mc.thePlayer.fishEntity.setPosition(pool.getX() + 0.5, pool.getY() + 0.5, pool.getZ() + 0.5);
                equipRod();
                break;
            case FISHING:
                int[] chance = FISHING[fishing];
                String expected = "Chances: Fish " + chance[2] + "%, Treasure " + chance[3] + "%, Junk " + chance[4] + "%";
                require(hud.frame.fishing.equals(Arrays.asList("Open water: no", "Treasure: possible", expected)),
                        "Fishing in a single water block: " + hud.frame.fishing);
                if (++fishing < FISHING.length) {
                    equipRod();
                    break;
                }
                mc.theWorld.setBlockState(new BlockPos(mc.thePlayer.fishEntity), Blocks.air.getDefaultState());
                mc.thePlayer.fishEntity.setDead();
                checks.pass("Fishing chances for plain, Luck I, Luck III and Luck III/Lure III rods");
                command("/fullbright 0");
                movement.core.addProperty("enabled", false);
                mc.thePlayer.removePotionEffect(Potion.moveSpeed.id);
                Arrays.fill(mc.thePlayer.inventory.mainInventory, null);
                Arrays.fill(mc.thePlayer.inventory.armorInventory, null);
                enter(Step.DISABLED);
                break;
            case DISABLED:
                require(Arrays.equals(light, original), "Vanilla light table not restored");
                require(!movement.visible() && !panel(hud, "statusEffect").visible(), "Disabled panel or expired effect still drawn");
                require(hud.frame.inventory.isEmpty() && panel(hud, "food").last().value.endsWith("N/A")
                        && panel(hud, "projectile").last().value.endsWith("N/A"), "Empty counts retained old inventory");
                movement.core.addProperty("enabled", true);
                command("/fullbright -0.25");
                enter(Step.NEGATIVE);
                break;
            case NEGATIVE:
                require(light[0] == -0.25f && light[15] == 1 && movement.visible(), "Negative ambient or re-enabled HUD");
                command("/fullbright 0");
                checks.pass("Fullbright persistence, NaN rejection, signed live lighting, exact restore and overlay visibility");
                command("/brainagehud");
                enter(Step.SETTINGS);
                break;
            case SETTINGS:
                require(mc.currentScreen instanceof ConfigFactory.Editor,
                        "Config command did not open settings");
                keys("key", "Escape");
                enter(Step.BACK);
                break;
            case BACK:
                require(mc.currentScreen == null, "Config did not close");
                checks.pass("Config command opens in world and returns to the game");
                reach.options.addProperty("updateOnAttackClick", true);
                mc.thePlayer.rotationPitch = mc.thePlayer.prevRotationPitch = 80;
                enter(Step.AIM);
                break;
            case AIM:
                require(hud.frame.target != null && !reach.visible(), "Click-only reach refreshed without a click");
                keys("mousedown", "1");
                enter(Step.CACHED);
                break;
            case CACHED:
                keys("mouseup", "1");
                require(reach.visible(), "Attack did not populate the reach panel");
                mc.thePlayer.rotationPitch = mc.thePlayer.prevRotationPitch = 12;
                return true;
            case SECOND:
                require(!reach.visible() && hud.frame.target == null, "Reach click cache leaked into second world");
                checks.pass("Reach click cache cleared on disconnect");
                return true;
            default: throw new AssertionError(step);
        }
        return false;
    }

    private void equipRod() {
        ItemStack rod = new ItemStack(Items.fishing_rod);
        int[] levels = FISHING[fishing];
        if (levels[0] > 0) rod.addEnchantment(Enchantment.luckOfTheSea, levels[0]);
        if (levels[1] > 0) rod.addEnchantment(Enchantment.lure, levels[1]);
        mc.thePlayer.inventory.mainInventory[mc.thePlayer.inventory.currentItem] = rod;
        enter(Step.FISHING);
    }

    void beforeUnload() throws Exception {
        require(reach.visible() && hud.frame.target == null, "Reach not retained while aiming away");
        command("/fullbright 1");
    }

    void unloading() { checkBright(); }

    void unloaded() {
        require(Arrays.equals(light, original), "World unload left the light override applied");
        hud.settings.options.addProperty("fullbright", 0);
        checks.pass("World unload restores the original light table");
    }

    private void checkBright() {
        for (float value : light) require(value == 1, "Fullbright did not cover every light level");
    }

    private void input() {
        KeyBinding sprint = mc.gameSettings.keyBindSprint, sneak = mc.gameSettings.keyBindSneak;
        KeyBinding toggleSprint = binding("Toggle Sprint"), toggleSneak = binding("Toggle Sneak");
        int sprintCode = sprint.getKeyCode(), sneakCode = sneak.getKeyCode();
        try {
            sprint.setKeyCode(-97);
            sneak.setKeyCode(-96);
            KeyBinding.resetKeyBindingArrayAndHash();
            press(toggleSprint);
            press(toggleSneak);
            require(hud.sprintToggled() && hud.sneakToggled() && sprint.isKeyDown() && sneak.isKeyDown(), "Mouse hold failed");
            press(toggleSprint);
            press(toggleSneak);
            require(!hud.sprintToggled() && !hud.sneakToggled() && !sprint.isKeyDown() && !sneak.isKeyDown(), "Mouse release failed");
        } finally {
            sprint.setKeyCode(sprintCode);
            sneak.setKeyCode(sneakCode);
            KeyBinding.resetKeyBindingArrayAndHash();
        }
        hud.settings.options.addProperty("enableToggleSprint", false);
        press(toggleSprint);
        hud.settings.options.addProperty("enableToggleSprint", true);
        MinecraftForge.EVENT_BUS.post(new InputEvent.KeyInputEvent());
        require(!hud.sprintToggled() && !sprint.isKeyDown(), "Disabled press replayed");
        checks.pass("Mouse-bound movement press and release; disabled input does not replay");
    }

    private static void press(KeyBinding binding) {
        KeyBinding.onTick(binding.getKeyCode());
        MinecraftForge.EVENT_BUS.post(new InputEvent.KeyInputEvent());
    }

    private String command(String text, String... expected) throws IllegalAccessException {
        mc.ingameGUI.getChatGUI().clearChatMessages();
        require(ClientCommandHandler.instance.executeCommand(mc.thePlayer, text) == 1, "Command failed: " + text);
        String output = chat();
        for (String part : expected) require(output.contains(part), text + " missing " + part + ": " + output);
        return output;
    }

    @SuppressWarnings("unchecked")
    private String chat() throws IllegalAccessException {
        StringBuilder output = new StringBuilder();
        for (ChatLine line : (List<ChatLine>) lines.get(mc.ingameGUI.getChatGUI())) {
            output.append(line.getChatComponent().getUnformattedText()).append('\n');
        }
        return output.toString();
    }
}
