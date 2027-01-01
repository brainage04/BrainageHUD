package io.github.brainage04.brainagehud.forge1710;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

import java.io.File;

@Mod(modid = "brainagehud", name = "BrainageHUD", useMetadata = true,
        acceptedMinecraftVersions = "[1.7.10]", acceptableRemoteVersions = "*",
        guiFactory = "io.github.brainage04.brainagehud.forge1710.ConfigFactory")
public final class BrainageHUD {
    private File configDirectory;

    @Mod.EventHandler
    public void prepare(FMLPreInitializationEvent event) {
        if (event.getSide().isClient() && Loader.isModLoaded("togglesprint")) {
            throw new IllegalStateException("BrainageHUD includes ToggleSprint. Remove ToggleSprint before starting Minecraft.");
        }
        configDirectory = event.getModConfigurationDirectory();
    }

    @Mod.EventHandler
    public void initialize(FMLInitializationEvent event) {
        if (event.getSide().isClient()) Client.initialize(configDirectory);
    }
}
