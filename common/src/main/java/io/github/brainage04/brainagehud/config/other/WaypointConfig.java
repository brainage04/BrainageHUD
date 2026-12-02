package io.github.brainage04.brainagehud.config.other;

import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class WaypointConfig {
    public static final int DEFAULT_WORLD_CENTRE_COLOUR = 0xFFFFFF;
    public static final int MIN_LABEL_SCALE_PERCENT = 50;
    public static final int MAX_LABEL_SCALE_PERCENT = 200;
    public static final int DEFAULT_LABEL_SCALE_PERCENT = 100;

    @ConfigEntry.Gui.Tooltip public boolean showInWorld = true;

    @ConfigEntry.Gui.Tooltip public boolean showWorldCentre = true;

    @ConfigEntry.ColorPicker public int worldCentreColour = DEFAULT_WORLD_CENTRE_COLOUR;

    @ConfigEntry.Gui.Tooltip public boolean showBeams = true;

    @ConfigEntry.Gui.Tooltip public boolean showMarkers = true;

    @ConfigEntry.Gui.Tooltip public boolean showLabels = true;

    @ConfigEntry.Gui.Tooltip public boolean alwaysShowNames = false;

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = MIN_LABEL_SCALE_PERCENT, max = MAX_LABEL_SCALE_PERCENT)
    public int labelScalePercent = DEFAULT_LABEL_SCALE_PERCENT;
}
