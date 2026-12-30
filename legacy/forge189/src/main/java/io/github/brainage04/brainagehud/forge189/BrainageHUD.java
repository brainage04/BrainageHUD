package io.github.brainage04.brainagehud.forge189;

import java.io.File;
import java.util.List;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiErrorScreen;
import net.minecraftforge.fml.client.CustomModLoadingErrorDisplayException;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

@Mod(modid = "brainagehud", name = "BrainageHUD", useMetadata = true, clientSideOnly = true,
        acceptedMinecraftVersions = "[1.8.9]", acceptableRemoteVersions = "*", dependencies = "before:togglesprint",
        guiFactory = "io.github.brainage04.brainagehud.forge189.ConfigFactory")
public final class BrainageHUD {
    private File configDirectory;

    @Mod.EventHandler
    public void prepare(FMLPreInitializationEvent event) {
        if (Loader.isModLoaded("togglesprint")) throw new ToggleSprintConflict();
        configDirectory = event.getModConfigurationDirectory();
    }

    @Mod.EventHandler
    public void initialize(FMLInitializationEvent event) {
        Client.initialize(configDirectory);
    }

    private static final class ToggleSprintConflict extends CustomModLoadingErrorDisplayException {
        private List<String> lines;

        ToggleSprintConflict() {
            super("BrainageHUD includes ToggleSprint. Remove the standalone ToggleSprint jar and restart Minecraft.", null);
        }

        @Override
        public void initGui(GuiErrorScreen screen, FontRenderer font) {
            lines = font.listFormattedStringToWidth(getMessage(), screen.width - 32);
        }

        @Override
        public void drawScreen(GuiErrorScreen screen, FontRenderer font, int x, int y, float partialTicks) {
            int top = (screen.height - lines.size() * 12) / 2;
            for (int i = 0; i < lines.size(); i++) {
                screen.drawCenteredString(font, lines.get(i), screen.width / 2, top + i * 12, 0xffffff);
            }
        }
    }
}
