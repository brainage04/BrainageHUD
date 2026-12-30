package io.github.brainage04.brainagehud.legacy;

import io.github.brainage04.brainagehud.forge189.ConfigFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.GuiModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.Display;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

/** Loaded only in the isolated Xvfb client. All screenshots come from the game's framebuffer. */
@Mod(modid = "brainagehud_client_checks", name = "BrainageHUD client checks", version = "test",
        clientSideOnly = true, dependencies = "required-after:brainagehud")
public final class ClientChecks {
    private enum Stage { MENU, PARENT, JOIN, CHECKS, DRAIN, UNLOAD, SECOND, MOVEMENT, ELEMENTS, OPEN, SCREEN, NUDGED, CLOSE, FINISH, DONE }
    private static final String[] SCREENS = {"settings", "editor", "waypoints"};
    private static final String[] KEYS = {"KP_Subtract", "F7", "u"};
    private final boolean capture = System.getenv("BRAINAGEHUD_MOVEMENT_DIR") != null;
    private final Minecraft mc = Minecraft.getMinecraft();
    private final StringBuilder results = new StringBuilder();
    private GuiScreen parent;
    private Stage stage = Stage.MENU;
    private LegacyHud hud;
    private ClientRegressions regressions;
    private MovementChecks movement;
    private volatile ElementChecks elements;
    private int ticks, screen, movedX;
    private boolean prepared;
    private boolean savingLayout;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void playerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof EntityPlayerMP && elements != null) {
            elements.serverTick((EntityPlayerMP) event.player);
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END || stage == Stage.DONE) return;
        try {
            require(++ticks < 1200, "Timeout at " + stage + ", screen=" + mc.currentScreen);
            switch (stage) {
                case MENU:
                    if (!(mc.currentScreen instanceof GuiMainMenu)) return;
                    if (!Display.isActive()) {
                        keys("search", "--onlyvisible", "--name", "Minecraft", "windowfocus", "--sync");
                        return;
                    }
                    require(binding("Open Element Editor").getKeyCode() == Keyboard.KEY_F7, "Lost F7 binding");
                    for (String label : new String[] {"Toggle Sprint", "Toggle Sneak", "Open Config", "Open Renderer Config",
                            "Manage Waypoints", "Create Waypoint", "Toggle Enchant Info Compact", "Inventory Stats"}) {
                        binding(label);
                    }
                    parent = new GuiModList(mc.currentScreen);
                    ConfigFactory factory = new ConfigFactory();
                    factory.initialize(mc);
                    GuiScreen editor = factory.mainConfigGuiClass().getConstructor(GuiScreen.class).newInstance(parent);
                    mc.displayGuiScreen(editor);
                    Field field = editor.getClass().getDeclaredField("hud");
                    field.setAccessible(true);
                    hud = (LegacyHud) field.get(editor);
                    keys("key", "Escape");
                    enter(Stage.PARENT);
                    break;
                case PARENT:
                    if (mc.currentScreen != parent) return;
                    pass("Mods settings return to the Mods list; Forge restored F7");
                    if (capture) {
                        ElementChecks.prepareCapture(mc);
                        mc.gameSettings.clouds = 0;
                    } else {
                        regressions = new ClientRegressions(this, hud);
                    }
                    launch("client-checks", Stage.JOIN);
                    break;
                case JOIN:
                case SECOND:
                    if (!joined()) return;
                    if (capture) {
                        movement = new MovementChecks(hud);
                        enter(Stage.MOVEMENT);
                    } else {
                        regressions.start(stage == Stage.SECOND);
                        enter(Stage.CHECKS);
                    }
                    break;
                case CHECKS:
                    if (regressions.tick()) {
                        if (regressions.second) drain(Stage.FINISH);
                        else enter(Stage.OPEN);
                    }
                    break;
                case MOVEMENT:
                    if (movement.tick()) {
                        pass("Six physical movement states, live panel labels, bounds and toggle release");
                        elements = new ElementChecks(hud, movement::key, movement::capture, (world, x, y, z, block) ->
                                world.setBlockState(new BlockPos(x, y, z), block.getDefaultState()));
                        enter(Stage.ELEMENTS);
                    }
                    break;
                case ELEMENTS:
                    if (movement.tickElements(elements)) {
                        pass("Live element captures and measured bounds");
                        enter(Stage.OPEN);
                    }
                    break;
                case OPEN:
                    mc.ingameGUI.getChatGUI().clearChatMessages();
                    keys("key", KEYS[screen]);
                    enter(Stage.SCREEN);
                    break;
                case SCREEN:
                    break;
                case NUDGED:
                    // A slow screenshot can put several tick callbacks before the next draw.
                    Panel moved = panel(hud, "toggleSprint");
                    if (moved.left != movedX && ticks < 40) return;
                    require(moved.left == movedX, "Right arrow: expected x=" + movedX + ", rendered "
                            + moved.left + ", stored " + moved.core.get("x"));
                    if (savingLayout) keys("mousemove", "1080", "918", "click", "1");
                    else keys("key", "Escape");
                    enter(Stage.CLOSE);
                    break;
                case CLOSE:
                    if (mc.currentScreen != null || ticks < 4) return;
                    if (screen == 1) {
                        int actual = panel(hud, "toggleSprint").core.get("x").getAsInt();
                        if (!savingLayout) {
                            require(actual == movedX - 1, "Escape left an unsaved offset");
                            savingLayout = true;
                            enter(Stage.OPEN);
                            return;
                        }
                        require(actual == movedX && new Settings(new File(mc.mcDataDir, "config")).panel("toggleSprint")
                                .getAsJsonObject("coreSettings").get("x").getAsInt() == movedX,
                                "Editor nudge not saved on Save & Close");
                        pass("Escape undoes a nudge; Save & Close preserves the next nudge on disk");
                    }
                    pass(KEYS[screen] + " opens " + SCREENS[screen] + " and returns to the world");
                    if (++screen < SCREENS.length) enter(Stage.OPEN);
                    else if (capture) drain(Stage.FINISH);
                    else {
                        regressions.beforeUnload();
                        drain(Stage.DRAIN);
                    }
                    break;
                case DRAIN:
                    if (ticks < 4) return;
                    regressions.unloading();
                    quitWorld();
                    enter(Stage.UNLOAD);
                    break;
                case UNLOAD:
                    if (ticks < 3) return;
                    regressions.unloaded();
                    launch("client-checks-second", Stage.SECOND);
                    break;
                case FINISH:
                    if (ticks < 4) return;
                    quitWorld();
                    finish("PASS Forge 1.8.9 / Java " + System.getProperty("java.version"));
                    break;
                default: throw new AssertionError(stage);
            }
        } catch (Exception | AssertionError failure) {
            finish("FAIL at " + stage + ": " + failure);
            throw failure;
        }
    }

    @SubscribeEvent
    public void rendered(TickEvent.RenderTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        try {
            if (stage == Stage.MOVEMENT) movement.rendered();
            if (stage == Stage.ELEMENTS) elements.rendered();
            if (stage == Stage.CHECKS) regressions.rendered();
            if (stage == Stage.SCREEN && ticks >= 6 && mc.currentScreen instanceof ConfigFactory.Editor) {
                shot(SCREENS[screen]);
                if (screen == 1) {
                    Panel p = panel(hud, "toggleSprint");
                    movedX = p.left + 1;
                    hud.click(p.left + 1, p.top + 1, 0);
                    hud.release();
                    keys("key", "Right");
                    enter(Stage.NUDGED);
                } else {
                    keys("key", "Escape");
                    enter(Stage.CLOSE);
                }
            }
        } catch (Exception | AssertionError failure) {
            finish("FAIL at " + stage + ": " + failure);
            throw failure;
        }
    }

    private void enter(Stage next) {
        stage = next;
        ticks = 0;
    }

    private void launch(String folder, Stage next) {
        enter(next);
        mc.launchIntegratedServer(folder, folder,
                new WorldSettings(1L, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT)
                        .setWorldName("3;minecraft:bedrock,2*minecraft:dirt,minecraft:grass;1;").enableCommands());
    }

    private boolean joined() {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null) return false;
        require(mc.isSingleplayer(), "Not an integrated server");
        if (ticks < 20) return false;
        if (!prepared) {
            prepared = true;
            ticks = 20;
            if (capture) player.sendChatMessage("/difficulty peaceful");
            player.sendChatMessage("/gamerule doMobSpawning false");
            player.sendChatMessage("/gamerule doDaylightCycle false");
            player.sendChatMessage("/time set 6000");
            player.sendChatMessage("/weather clear 1000");
            player.sendChatMessage("/tp " + player.getName() + " 0.5 4 0.5 0 12");
            return false;
        }
        if (ticks < 65) return false;
        prepared = false;
        require(mc.displayWidth == 1920 && mc.displayHeight == 1080 && new ScaledResolution(mc).getScaleFactor() == 3,
                "Expected 1920x1080 GUI scale 3");
        require(player.posX == 0.5 && player.posY == 4 && player.posZ == 0.5 && "Plains".equals(hud.frame.biome),
                "Incorrect flat-world spawn: " + player.getPosition() + " / " + hud.frame.biome);
        require(mc.theWorld.getBlockState(new BlockPos(0, 0, 0)).getBlock() == Blocks.bedrock
                && mc.theWorld.getBlockState(new BlockPos(0, 1, 0)).getBlock() == Blocks.dirt
                && mc.theWorld.getBlockState(new BlockPos(0, 2, 0)).getBlock() == Blocks.dirt
                && mc.theWorld.getBlockState(new BlockPos(0, 3, 0)).getBlock() == Blocks.grass,
                "Expected classic superflat layers");
        require(Display.isActive(), "Minecraft did not receive X focus");
        mc.setIngameFocus();
        mc.ingameGUI.getChatGUI().clearChatMessages();
        mc.guiAchievement.clearAchievements();
        return true;
    }

    private void drain(Stage next) {
        mc.getNetHandler().getNetworkManager().disableAutoRead();
        enter(next);
    }

    private void quitWorld() throws InterruptedException {
        // Disconnect first. loadWorld(null) can otherwise enqueue work on a server exiting its loop.
        IntegratedServer server = mc.getIntegratedServer();
        mc.theWorld.sendQuittingDisconnectingPacket();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (!server.isServerStopped()) {
            require(System.nanoTime() < deadline, "Integrated server failed to stop");
            Thread.sleep(10);
        }
        mc.loadWorld(null);
        // A shutdown request takes effect after the current frame. Never render with neither
        // a world nor a screen, including when closing the final test world.
        mc.displayGuiScreen(new GuiMainMenu());
    }

    void pass(String message) {
        results.append(message).append('\n');
        System.out.println("CLIENT CHECK PASS: " + message);
    }

    private void finish(String outcome) throws IOException {
        enter(Stage.DONE);
        Files.write(new File(mc.mcDataDir, "result.txt").toPath(), (outcome + "\n" + results).getBytes(StandardCharsets.UTF_8));
        mc.shutdown();
    }

    static Panel panel(LegacyHud hud, String id) {
        for (Panel panel : hud.panels.all) if (panel.id.equals(id)) return panel;
        throw new AssertionError("Missing panel " + id);
    }

    static KeyBinding binding(String label) {
        KeyBinding found = null;
        for (KeyBinding key : Minecraft.getMinecraft().gameSettings.keyBindings) {
            if (!label.equals(key.getKeyDescription())) continue;
            require(found == null, "Duplicate control: " + label);
            found = key;
        }
        require(found != null, "Missing control: " + label);
        return found;
    }

    static void keys(String... args) throws IOException, InterruptedException {
        String[] cmd = new String[args.length + 1];
        cmd[0] = "xdotool";
        System.arraycopy(args, 0, cmd, 1, args.length);
        require(new ProcessBuilder(cmd).inheritIO().start().waitFor() == 0, "Failed: " + Arrays.toString(cmd));
    }

    static void shot(String name) throws IOException {
        Minecraft mc = Minecraft.getMinecraft();
        File image = new File(mc.mcDataDir, "screenshots/" + name + ".png");
        Files.deleteIfExists(image.toPath());
        ScreenShotHelper.saveScreenshot(mc.mcDataDir, image.getName(), mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        require(image.length() > 0, "Screenshot failed: " + image);
    }

    static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
