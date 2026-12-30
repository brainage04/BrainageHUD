package io.github.brainage04.brainagehud.forge189;

import io.github.brainage04.brainagehud.legacy.GpuTiming;
import io.github.brainage04.brainagehud.legacy.LegacyHud;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.S03PacketTimeUpdate;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

public final class Client {
    private static Client instance;
    private final Minecraft mc = Minecraft.getMinecraft();
    private final LegacyHud hud;
    private final Observations observations = new Observations();
    private final Waypoints waypoints = new Waypoints();
    private final GpuTiming gpu = new GpuTiming();
    // Forge saves key_<description> in options.txt. Keep the old descriptions, including spaces.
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
        MinecraftForge.EVENT_BUS.register(instance);
    }

    private Client(File directory) {
        hud = new LegacyHud(directory);
        hud.frame.inventoryStats = () -> Observations.inventoryStats(mc.thePlayer.inventory);
        ((IReloadableResourceManager) mc.getResourceManager()).registerReloadListener(Canvas.INSTANCE);
        for (String name : new String[]{"waypoints", "fullbright", "blacklistedenchants", "getenchants", "getenchantinfo",
                "inventorystats", "brainagehudconfig", "hudelementeditor", "hudrendererlibconfig", "toggleenchantinfocompact"}) {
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

    // Hold the vanilla binding rather than changing the player. Vanilla still enforces movement restrictions.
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

    private void toggleCompact() {
        feedback("Enchant Info compact mode is now " + (hud.toggleCompact() ? "§aOn" : "§cOff") + "§r.");
    }

    @SubscribeEvent
    public void input(InputEvent event) {
        if (mc.thePlayer == null || mc.currentScreen != null) return;
        if (sprint.isPressed()) hud.toggleSprint();
        if (sneak.isPressed()) hud.toggleSneak();
        if (compact.isPressed()) toggleCompact();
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
            if (connected) disconnect();
            return;
        }
        connected = true;
        observations.update(mc, hud.frame, hud.fullbright());
        hud.tick();
        // GuiChat dismisses itself after dispatching the command.
        if (openScreen) {
            openScreen = false;
            mc.displayGuiScreen(new ConfigFactory.Editor(null, hud));
        }
    }

    @SubscribeEvent
    public void unload(WorldEvent.Unload event) {
        if (event.world.isRemote && connected) disconnect();
    }

    private void disconnect() {
        observations.disconnect();
        gpu.close();
        hud.disconnect();
        connected = openScreen = false;
    }

    @SubscribeEvent
    public void renderTick(TickEvent.RenderTickEvent event) {
        if (!connected || !hud.gpuTimingEnabled()) gpu.close();
        else if (event.phase == TickEvent.Phase.START) gpu.start();
        else gpu.end(hud.frame);
    }

    @SubscribeEvent
    public void overlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || !connected || mc.gameSettings.hideGUI
                || mc.gameSettings.showDebugInfo || mc.currentScreen instanceof ConfigFactory.Editor) return;
        Canvas.begin();
        hud.draw(Canvas.INSTANCE, event.resolution.getScaledWidth(), event.resolution.getScaledHeight());
        Canvas.end();
    }

    @SubscribeEvent
    public void world(RenderWorldLastEvent event) {
        if (connected && !mc.gameSettings.hideGUI) waypoints.render(hud, event.partialTicks);
    }

    @SubscribeEvent
    public void tooltip(ItemTooltipEvent event) {
        if (hud.highlightMaxLevelEnchants()) Enchants.highlight(event.itemStack, event.toolTip);
    }

    @SubscribeEvent
    public void sound(PlaySoundEvent event) {
        ISound sound = event.result;
        if (sound != null && mc.thePlayer != null) {
            hud.sound(sound.getSoundLocation().getResourcePath(), sound.getXPosF(), sound.getYPosF(), sound.getZPosF(),
                    sound.getVolume(), sound.canRepeat());
        }
    }

    @SubscribeEvent
    public void network(FMLNetworkEvent.ClientConnectedToServerEvent event) {
        NetworkManager manager = event.manager;
        manager.channel().pipeline().addBefore("packet_handler", "brainagehud_time", new ChannelInboundHandlerAdapter() {
            @Override
            public void channelRead(ChannelHandlerContext context, Object packet) {
                if (packet instanceof S03PacketTimeUpdate) {
                    long totalTicks = ((S03PacketTimeUpdate) packet).getTotalWorldTime();
                    mc.addScheduledTask(() -> {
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
        if (message == null) openScreen = true;
        else for (String line : message.split("\n")) mc.thePlayer.addChatMessage(new ChatComponentText(line));
    }

    private final class Command extends CommandBase {
        private final String name;

        private Command(String name) {
            this.name = name;
        }

        @Override public String getCommandName() { return name; }
        @Override public String getCommandUsage(ICommandSender sender) { return "/" + name; }
        @Override public int getRequiredPermissionLevel() { return 0; }

        @Override
        public List<String> getCommandAliases() {
            return name.equals("brainagehudconfig") ? Arrays.asList("brainagehud", "togglesprint") : Collections.emptyList();
        }

        @Override
        public void processCommand(ICommandSender sender, String[] args) {
            switch (name) {
                case "brainagehudconfig":
                    if (args.length == 0) hud.openSettings();
                    else if (args.length == 1 && args[0].equalsIgnoreCase("gui")) hud.openEditor();
                    else if (args.length == 1 && args[0].equalsIgnoreCase("compact")) {
                        toggleCompact();
                        return;
                    } else {
                        feedback("Usage: /brainagehud [gui|compact]");
                        return;
                    }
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
                case "toggleenchantinfocompact":
                    toggleCompact();
                    break;
                case "getenchants":
                    feedback(Enchants.list(hud, mc.thePlayer.getHeldItem(), args));
                    break;
                case "getenchantinfo":
                    feedback(Enchants.info(args));
                    break;
                case "blacklistedenchants":
                    feedback(Enchants.blacklist(hud, args));
                    break;
                default:
                    feedback(hud.command(name, args));
            }
        }

        @Override
        public List<String> addTabCompletionOptions(ICommandSender sender, String[] args, BlockPos pos) {
            if (args.length == 1) {
                switch (name) {
                    case "brainagehudconfig": return getListOfStringsMatchingLastWord(args, "gui", "compact");
                    case "getenchants": return getListOfStringsMatchingLastWord(args, Item.itemRegistry.getKeys());
                    case "getenchantinfo": return getListOfStringsMatchingLastWord(args, Enchantment.func_181077_c());
                    case "blacklistedenchants": return getListOfStringsMatchingLastWord(args, "add", "remove", "query");
                    case "waypoints": return getListOfStringsMatchingLastWord(args, "add", "remove", "list");
                }
            } else if (args.length > 1) {
                boolean remove = args[0].equalsIgnoreCase("remove");
                if (name.equals("blacklistedenchants") && args.length == 2 && (remove || args[0].equalsIgnoreCase("add"))) {
                    return getListOfStringsMatchingLastWord(args, Enchants.suggestions(hud, remove));
                }
                if (name.equals("waypoints") && remove) {
                    String typed = String.join(" ", Arrays.asList(args).subList(1, args.length));
                    List<String> result = new ArrayList<>();
                    for (String point : hud.waypointNames()) {
                        if (point.contains(" ")) point = '"' + point + '"';
                        if (point.regionMatches(true, 0, typed, 0, typed.length())) {
                            result.add(args[args.length - 1] + point.substring(typed.length()));
                        }
                    }
                    return result;
                }
            }
            return Collections.emptyList();
        }
    }
}
