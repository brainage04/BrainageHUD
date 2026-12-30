package io.github.brainage04.brainagehud.legacy;

import io.github.brainage04.brainagehud.shared.CaptureInputs;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;
import org.lwjgl.input.Keyboard;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

/** Shared by the two throwaway Forge clients. Observe the live HUD; never draw into the framebuffer. */
public final class ElementChecks {
    public interface Input { void send(String action, String key) throws IOException, InterruptedException; }
    public interface Capture { void save(String name) throws IOException; }
    public interface SetBlock { void set(World world, int x, int y, int z, Block block); }

    private enum Scene {
        IDLE("position", "performance", "network", "dateTime", "entity"),
        WALK("motion", "keystrokes"), STOP, EQUIP,
        PICKUP("itemLog", "food", "projectile", "armourInfo", "enchantInfo", "statusEffect", "reach"),
        COW("subtitles"), BASE("waypoints-world"), POND, CAST("fishing"), DONE;

        final String[] names;
        Scene(String... names) { this.names = names; }
    }

    private final Minecraft mc = Minecraft.getMinecraft();
    private final int particles = mc.gameSettings.particleSetting;
    private final LegacyHud hud;
    private final Input input;
    private final Capture capture;
    private final SetBlock blocks;
    private final StringBuilder bounds = new StringBuilder("event\tleft\ttop\twidth\theight\n");
    private Scene scene;
    private volatile Scene request;
    private int ticks, frames, index;
    private long since;

    public ElementChecks(LegacyHud hud, Input input, Capture capture, SetBlock blocks) {
        this.hud = hud;
        this.input = input;
        this.capture = capture;
        this.blocks = blocks;
        configure(true);
        enter(Scene.IDLE);
    }

    /** These clients run one comparison in a disposable game directory. */
    public static void prepareCapture(Minecraft mc) {
        mc.gameSettings.fovSetting = 70;
        mc.gameSettings.gammaSetting = 0.5F;
        mc.gameSettings.renderDistanceChunks = 6;
        mc.gameSettings.viewBobbing = false;
        mc.gameSettings.thirdPersonView = 0;
        CaptureInputs.current = new CaptureInputs();
    }

    private void configure(boolean enabled) {
        panel("entity").core.addProperty("enabled", enabled);
        panel("motion").core.addProperty("enabled", enabled);
        hud.panels.dirty = true;
    }

    private Panel panel(String name) {
        for (Panel panel : hud.panels.all) if (panel.id.equals(name)) return panel;
        throw new AssertionError("Missing panel " + name);
    }

    private void enter(Scene next) {
        scene = next;
        ticks = index = frames = 0;
        switch (next) {
            case IDLE: case EQUIP: case PICKUP: case COW: case BASE: case POND:
                request = next;
                break;
        }
    }

    /** Run only on the integrated server's player tick. Inventory, pickups and terrain sync normally. */
    public void serverTick(EntityPlayerMP player) {
        Scene work = request;
        if (work == null) return;
        World world = player.worldObj;
        switch (work) {
            case IDLE:
                player.playerNetServerHandler.setPlayerLocation(0.5, 4, 0.5, 0, 12);
                break;
            case EQUIP:
                player.playerNetServerHandler.setPlayerLocation(0.5, 4, 0.5, 0, 12);
                blocks.set(world, 0, 5, 3, Blocks.stone);
                ItemStack pick = new ItemStack(Items.diamond_pickaxe);
                pick.addEnchantment(Enchantment.silkTouch, 1);
                player.inventory.mainInventory[0] = pick;
                player.inventory.mainInventory[1] = new ItemStack(Items.fishing_rod);
                player.inventory.mainInventory[10] = new ItemStack(Items.apple, 3);
                player.inventory.mainInventory[11] = new ItemStack(Items.apple, 5);
                player.inventory.armorInventory[0] = new ItemStack(Items.iron_boots, 1, 60);
                player.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, 2400, 1));
                break;
            case PICKUP:
                // A separate pickup after slot sync keeps the newest item-log row consistent across clients.
                world.spawnEntityInWorld(new EntityItem(world, 0.5, 4, 0.5, new ItemStack(Items.snowball, 4)));
                break;
            case COW:
                world.playSoundEffect(-3, 4, 6, "mob.cow.say", 1, 1);
                break;
            case BASE:
                blocks.set(world, 0, 5, 3, Blocks.air);
                break;
            case POND:
                for (int x = -8; x <= 8; x++) {
                    for (int z = 1; z <= 24; z++) {
                        for (int y = 1; y <= 3; y++) blocks.set(world, x, y, z, Blocks.water);
                    }
                }
                player.playerNetServerHandler.setPlayerLocation(0.5, 4, 0.5, 0, 25);
                break;
            default: throw new AssertionError(work);
        }
        request = null;
    }

    public boolean tick() throws IOException {
        if (scene == Scene.DONE) {
            Files.write(new File(mc.mcDataDir, "screenshots/element-bounds.tsv").toPath(),
                    bounds.toString().getBytes(StandardCharsets.UTF_8));
            return true;
        }
        mc.guiAchievement.clearAchievements();
        if (++ticks > 200) {
            HudFrame f = hud.frame;
            throw new AssertionError("Timeout at " + scene + " #" + index + ", request=" + request + ", frames=" + frames
                    + ", z=" + f.z + ", pitch=" + f.pitch + ", target=" + f.target + ", held=" + f.heldName
                    + ", inventory=" + f.inventory.keySet() + ", sounds=" + hud.history.sounds.keySet() + ", fishing=" + f.fishing);
        }
        return false;
    }

    private boolean ready() {
        if (request != null || mc.currentScreen != null || !mc.inGameHasFocus || hud.panels.dirty) return false;
        HudFrame f = hud.frame;
        boolean forward = f.forward && f.moving && Keyboard.isKeyDown(Keyboard.KEY_W);
        switch (scene) {
            case IDLE:
                return f.x == 0.5 && f.y == 4 && f.z == 0.5 && f.yaw == 0 && f.pitch == 12
                        && !mc.theWorld.isRaining() && mc.theWorld.getWorldTime() == 6000 && f.fps > 0
                        && hud.history.tps > 0 && hud.history.ping >= 0 && !f.entities.isEmpty();
            case WALK: return forward && f.dz > 0.2;
            case STOP: return !f.forward && !f.moving && !Keyboard.isKeyDown(Keyboard.KEY_W) && Math.abs(f.dz) < 0.001;
            case EQUIP: case PICKUP:
                HudFrame.Count apples = f.inventory.get("Apple"), snowballs = f.inventory.get("Snowball");
                boolean loaded = apples != null && apples.total == 8 && apples.slots.equals(Arrays.asList(3, 5))
                        && f.equipment.size() == 2 && f.equipment.get(0).damage == 60
                        && "Iron Boots".equals(f.equipment.get(0).name)
                        && "Diamond Pickaxe".equals(f.heldName) && f.equipment.get(1).damage == 0
                        && f.enchants.size() == 1 && Integer.valueOf(1).equals(f.enchants.get("minecraft:silk_touch"))
                        && panel("statusEffect").visible() && "Speed II".equals(panel("statusEffect").last().value)
                        && "1:57".equals(panel("statusEffect").last().duration)
                        && "Stone".equals(f.target) && f.targetX == 0 && f.targetY == 5 && f.targetZ == 3;
                if (scene == Scene.EQUIP) return loaded;
                History.Change newest = hud.history.changes.peekFirst();
                return loaded && snowballs != null && snowballs.total == 4
                        && (index != 0 || newest != null && newest.name.equals("Snowball") && newest.delta == 4);
            case COW: return hud.history.sounds.containsKey("Cow moos");
            case BASE: return f.target == null && hud.waypoints.find("Base").visible;
            case POND: return "Fishing Rod".equals(f.heldName) && f.pitch == 25 && f.target == null;
            case CAST:
                return mc.thePlayer.fishEntity != null && f.fishing.equals(Arrays.asList(
                        "Open water: yes", "Treasure: possible", "Chances: Fish 85%, Treasure 5%, Junk 10%"));
            default: throw new AssertionError(scene);
        }
    }

    public void rendered() throws IOException, InterruptedException {
        if (scene == Scene.DONE) return;
        String name = scene.names.length == 0 ? null : scene.names[index];
        Panel panel = name == null || scene == Scene.BASE ? null : panel(name);
        if (!ready() || panel != null && !panel.visible()) {
            frames = 0;
            return;
        }
        // Render END precedes the buffer swap. Start the clock after one eligible frame has been presented.
        if (++frames == 2) since = System.nanoTime();
        if (frames < 5 || System.nanoTime() - since < 400_000_000L) return;
        if (name != null) {
            capture.save(name);
            bounds.append(name).append('\t');
            if (panel == null) bounds.append("0\t0\t1920\t1080\n");
            else bounds.append(panel.left * 3).append('\t').append(panel.top * 3).append('\t')
                    .append(panel.width * 3).append('\t').append(panel.height * 3).append('\n');
            frames = ticks = 0;
            if (++index < scene.names.length) return;
        }
        switch (scene) {
            case IDLE:
                input.send("keydown", "w");
                enter(Scene.WALK);
                break;
            case WALK:
                input.send("keyup", "w");
                enter(Scene.STOP);
                break;
            case STOP:
                // Vanilla's minimal particles keep Speed swirls from hiding the world-space marker.
                mc.gameSettings.particleSetting = 2;
                enter(Scene.EQUIP);
                break;
            case EQUIP:
                enter(Scene.PICKUP);
                break;
            case PICKUP:
                mc.gameSettings.setSoundLevel(SoundCategory.MUSIC, 0);
                mc.gameSettings.setSoundLevel(SoundCategory.MASTER, 1);
                enter(Scene.COW);
                break;
            case COW:
                mc.gameSettings.setSoundLevel(SoundCategory.MASTER, 0);
                Waypoints.Point base = hud.waypoints.create();
                base.name = "Base";
                base.x = 3;
                base.y = 4;
                base.z = 14;
                base.colour = 0xff55ff;
                String problem = hud.waypoints.store(null, base);
                if (problem != null) throw new AssertionError(problem);
                enter(Scene.BASE);
                break;
            case BASE:
                hud.command("waypoints", new String[]{"remove", "Base"});
                input.send("key", "2");
                enter(Scene.POND);
                break;
            case POND:
                input.send("click", "3");
                enter(Scene.CAST);
                break;
            case CAST:
                input.send("click", "3");
                mc.gameSettings.particleSetting = particles;
                configure(false);
                enter(Scene.DONE);
                break;
            default: throw new AssertionError(scene);
        }
    }
}
