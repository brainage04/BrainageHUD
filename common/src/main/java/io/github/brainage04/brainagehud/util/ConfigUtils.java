package io.github.brainage04.brainagehud.util;

import io.github.brainage04.brainagehud.config.core.ModConfig;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigHolder;

public class ConfigUtils {
    private static ConfigHolder<ModConfig> holder;

    public static ModConfig getConfig() {
        if (holder == null) {
            holder = AutoConfig.getConfigHolder(ModConfig.class);
        }
        return holder.getConfig();
    }

    public static void saveConfig() {
        AutoConfig.getConfigHolder(ModConfig.class).save();
    }
}
