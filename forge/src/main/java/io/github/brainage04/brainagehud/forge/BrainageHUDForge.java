package io.github.brainage04.brainagehud.forge;

import io.github.brainage04.brainagehud.BrainageHUD;
import io.github.brainage04.brainagehud.command.core.ModCommands;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.event.ModTickEvents;
import io.github.brainage04.brainagehud.event.ModTooltipEvents;
import io.github.brainage04.brainagehud.waypoint.WaypointLabels;
import me.shedaniel.autoconfig.AutoConfigClient;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(BrainageHUD.MOD_ID)
public final class BrainageHUDForge {
    public BrainageHUDForge(final FMLJavaModLoadingContext context) {
        context.registerDisplayTest(IExtensionPoint.DisplayTest.IGNORE_ALL_VERSION);
        if (!FMLEnvironment.dist.isClient()) {
            return;
        }
        BrainageHUD.initialize();
        ConfigScreenHandler.ConfigScreenFactory.register(
                context, parent -> AutoConfigClient.getConfigScreen(ModConfig.class, parent).get());
        AddGuiOverlayLayersEvent.BUS.addListener(
                event -> {
                    final ForgeLayeredDraw draw = event.getLayeredDraw();
                    draw.addAbove(
                            ForgeLayeredDraw.PRE_SLEEP_STACK,
                            Identifier.fromNamespaceAndPath(BrainageHUD.MOD_ID, "waypoint_labels"),
                            ForgeLayeredDraw.CAMERA_OVERLAY,
                            (graphics, deltaTracker) -> WaypointLabels.extract(graphics));
                    draw.addBelow(
                            ForgeLayeredDraw.VANILLA_ROOT,
                            Identifier.fromNamespaceAndPath(
                                    BrainageHUD.MOD_ID, "waypoint_labels_without_hud"),
                            ForgeLayeredDraw.SLEEP_OVERLAY,
                            (graphics, deltaTracker) -> {
                                if (Minecraft.getInstance().gui.hud.isHidden()) {
                                    WaypointLabels.extract(graphics);
                                }
                            });
                });
        TickEvent.ClientTickEvent.Pre.BUS.addListener(event -> ModTickEvents.onClientTick());
        ItemTooltipEvent.BUS.addListener(
                event -> ModTooltipEvents.onItemTooltip(event.getItemStack(), event.getToolTip()));
        RegisterClientCommandsEvent.BUS.addListener(
                event ->
                        ModCommands.registerClientCommands(
                                event.getDispatcher(), event.getBuildContext()));
    }
}
