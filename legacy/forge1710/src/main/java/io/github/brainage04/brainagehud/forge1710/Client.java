package io.github.brainage04.brainagehud.forge1710;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.ObfuscationReflectionHelper;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import io.github.brainage04.brainagehud.legacy.GpuTiming;
import io.github.brainage04.brainagehud.legacy.LegacyHud;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommand;
import net.minecraft.command.ICommandSender;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.S03PacketTimeUpdate;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent17;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.File;

public final class Client {
    private static Client instance;
    private final Minecraft mc = Minecraft.getMinecraft();
    private final Canvas canvas = new Canvas();
    private final LegacyHud hud;
    private final Waypoints waypoints = new Waypoints();
    private final Observations observations = new Observations();
    private final GpuTiming timing = new GpuTiming();
    private final KeyBinding sprint = bind("Toggle Sprint", Keyboard.KEY_RCONTROL);
    private final KeyBinding sneak = bind("Toggle Sneak", Keyboard.KEY_RSHIFT);
    private final KeyBinding settings = bind("Open Config", Keyboard.KEY_SUBTRACT);
    private final KeyBinding renderer = bind("Open Renderer Config", Keyboard.KEY_NUMPADENTER);
    private final KeyBinding editor = bind("Open Element Editor", Keyboard.KEY_ADD);
    private final KeyBinding manage = bind("Manage Waypoints", Keyboard.KEY_U);
    private final KeyBinding create = bind("Create Waypoint", Keyboard.KEY_B);
    private final KeyBinding compact = bind("Toggle Enchant Info Compact", Keyboard.KEY_K);
    private final KeyBinding inventory = bind("Inventory Stats", Keyboard.KEY_NONE);
    private boolean sprintHeld, sneakHeld, connected, openScreen;

    static void initialize(File directory) {
        instance = new Client(directory);
        FMLCommonHandler.instance().bus().register(instance);
        MinecraftForge.EVENT_BUS.register(instance);
    }

    private Client(File directory) {
        hud = new LegacyHud(directory);
        hud.frame.inventoryStats = () -> Observations.inventoryStats(mc.thePlayer);
        for (String name : new String[]{"waypoints", "fullbright", "blacklistedenchants", "getenchants",
                "getenchantinfo", "inventorystats", "brainagehudconfig", "hudelementeditor", "hudrendererlibconfig"}) {
            ClientCommandHandler.instance.registerCommand(new Command(name));
        }
    }

    static LegacyHud settings() {
        instance.hud.openSettings();
        return instance.hud;
    }

    private static KeyBinding bind(String label, int code) {
        KeyBinding key = new KeyBinding(label, code, "BrainageHUD");
        ClientRegistry.registerKeyBinding(key);
        return key;
    }

    // Simulate only a held vanilla binding. Vanilla still checks hunger, collisions,
    // riding and item use. Restore the physical state when control returns to it.
    private static boolean hold(KeyBinding key, boolean held, boolean requested, boolean inGame) {
        boolean active = inGame && requested && key.getKeyCode() != Keyboard.KEY_NONE;
        if (active || held) {
            KeyBinding.setKeyBindState(key.getKeyCode(), active || (inGame && GameSettings.isKeyDown(key)));
        }
        return active;
    }

    private void movement() {
        boolean inGame = mc.thePlayer != null && mc.currentScreen == null && mc.inGameHasFocus;
        GameSettings keys = mc.gameSettings;
        sprintHeld = hold(keys.keyBindSprint, sprintHeld, hud.sprintToggled(), inGame);
        sneakHeld = hold(keys.keyBindSneak, sneakHeld, hud.sneakToggled(), inGame);
    }

    @SubscribeEvent
    public void input(InputEvent event) {
        if (mc.thePlayer == null || mc.currentScreen != null) return;
        if (sprint.isPressed()) hud.toggleSprint();
        if (sneak.isPressed()) hud.toggleSneak();
        if (compact.isPressed()) feedback("Enchant Info compact mode is now " + (hud.toggleCompact() ? "On." : "Off."));
        if (inventory.isPressed()) feedback(hud.command("inventorystats", new String[0]));
        if (settings.isPressed()) {
            hud.openSettings();
            openScreen = true;
        } else if (renderer.isPressed()) {
            hud.openRenderer();
            openScreen = true;
        } else if (editor.isPressed()) {
            hud.openEditor();
            openScreen = true;
        } else if (manage.isPressed()) {
            hud.openWaypoints();
            openScreen = true;
        } else if (create.isPressed()) {
            feedback(hud.createWaypoint());
        }
        if (event instanceof InputEvent.MouseInputEvent && Mouse.getEventButtonState()) {
            if (Mouse.getEventButton() == 0) hud.leftClick();
            if (Mouse.getEventButton() == 1) hud.rightClick();
        }
        movement();
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            movement();
            return;
        }
        if (mc.thePlayer == null || mc.theWorld == null) {
            if (connected) {
                timing.close();
                hud.disconnect();
                observations.disconnect();
                connected = false;
                openScreen = false;
            }
            return;
        }
        connected = true;
        observations.update(mc, hud.frame, hud.fullbright());
        hud.tick();
        // Opening from a chat command must wait until GuiChat has dismissed itself.
        if (openScreen) {
            openScreen = false;
            mc.displayGuiScreen(new ConfigFactory.Editor(null, hud));
        }
    }

    @SubscribeEvent
    public void renderTime(TickEvent.RenderTickEvent event) {
        if (!connected) return;
        if (!hud.gpuTimingEnabled()) timing.close();
        else if (event.phase == TickEvent.Phase.START) timing.start();
        else timing.end(hud.frame);
    }

    @SubscribeEvent
    public void overlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || !connected || mc.gameSettings.hideGUI
                || mc.gameSettings.showDebugInfo || mc.currentScreen instanceof ConfigFactory.Editor) return;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        hud.draw(canvas, event.resolution.getScaledWidth(), event.resolution.getScaledHeight());
        GL11.glPopAttrib();
    }

    @SubscribeEvent
    public void world(RenderWorldLastEvent event) {
        if (connected && !mc.gameSettings.hideGUI) waypoints.render(mc, hud, event.partialTicks);
    }

    @SubscribeEvent
    public void tooltip(ItemTooltipEvent event) {
        if (hud.highlightMaxLevelEnchants()) Enchants.highlight(event.itemStack, event.toolTip);
    }

    @SubscribeEvent
    public void sound(PlaySoundEvent17 event) {
        ISound sound = event.result;
        if (sound != null && mc.thePlayer != null) {
            hud.sound(sound.getSoundLocation().getResourcePath(), sound.getXPosF(), sound.getYPosF(), sound.getZPosF(),
                    sound.getVolume(), sound.canRepeat());
        }
    }

    @SubscribeEvent
    public void network(FMLNetworkEvent.ClientConnectedToServerEvent event) {
        NetworkManager manager = event.manager;
        Channel channel = ObfuscationReflectionHelper.getPrivateValue(NetworkManager.class, manager,
                "channel", "field_150746_k");
        channel.pipeline().addBefore("packet_handler", "brainagehud_time", new ChannelInboundHandlerAdapter() {
            @Override
            public void channelRead(ChannelHandlerContext context, Object packet) throws Exception {
                if (packet instanceof S03PacketTimeUpdate) {
                    long totalTicks = ((S03PacketTimeUpdate) packet).func_149366_c();
                    mc.addScheduledTask((Runnable) () -> {
                        if (mc.getNetHandler() != null && mc.getNetHandler().getNetworkManager() == manager) {
                            hud.timePacket(totalTicks);
                        }
                    });
                }
                context.fireChannelRead(packet);
            }
        });
    }

    private void feedback(String message) {
        if (message == null) {
            openScreen = true;
        } else {
            for (String line : message.split("\n")) mc.thePlayer.addChatMessage(new ChatComponentText(line));
        }
    }

    private final class Command extends CommandBase {
        private final String name;

        private Command(String name) {
            this.name = name;
        }

        @Override public String getCommandName() { return name; }
        @Override public String getCommandUsage(ICommandSender sender) { return "/" + name; }
        @Override public int getRequiredPermissionLevel() { return 0; }
        @Override public int compareTo(Object other) { return compareTo((ICommand) other); }

        @Override
        public void processCommand(ICommandSender sender, String[] args) {
            switch (name) {
                case "brainagehudconfig":
                    hud.openSettings();
                    openScreen = true;
                    break;
                case "hudrendererlibconfig":
                    hud.openRenderer();
                    openScreen = true;
                    break;
                case "hudelementeditor":
                    hud.openEditor();
                    openScreen = true;
                    break;
                case "getenchants":
                    feedback(Enchants.list(hud, mc.thePlayer.getHeldItem(), args));
                    break;
                case "getenchantinfo":
                    feedback(Enchants.info(args));
                    break;
                default:
                    feedback(hud.command(name, args));
            }
        }
    }
}
