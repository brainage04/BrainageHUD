package io.github.brainage04.brainagehud.config.other;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
public class WaypointConfig {
    @ConfigEntry.Gui.Tooltip public boolean showInWorld = true;

    @ConfigEntry.Gui.Tooltip public boolean showWorldCentre = true;

    @ConfigEntry.ColorPicker
    public int worldCentreColour = ConfigDefaults.WAYPOINT_DEFAULT_WORLD_CENTRE_COLOUR;

    @ConfigEntry.Gui.Tooltip public boolean showBeams = true;

    @ConfigEntry.Gui.Tooltip public boolean showMarkers = true;

    @ConfigEntry.Gui.Tooltip public boolean showLabels = true;

    @ConfigEntry.Gui.Tooltip public boolean alwaysShowNames = false;

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(
            min = ConfigDefaults.WAYPOINT_MIN_LABEL_SCALE_PERCENT,
            max = ConfigDefaults.WAYPOINT_MAX_LABEL_SCALE_PERCENT)
    public int labelScalePercent = ConfigDefaults.WAYPOINT_DEFAULT_LABEL_SCALE_PERCENT;
}
