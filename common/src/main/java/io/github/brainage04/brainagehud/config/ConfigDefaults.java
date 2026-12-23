package io.github.brainage04.brainagehud.config;

/**
 * With every element on, the default positions keep the elements apart from a 427x240 GUI up, the
 * least a 16:9 window gives. Elements with the same position stack below each other, and those in a
 * corner are equally far from both of its edges. HudLayoutClientGameTest checks them in four sizes.
 */
public final class ConfigDefaults {
    /** Food, Entities and Projectiles are one stack in the bottom right corner at this place. */
    public static final int LIST_STACK_DEFAULT_X = -5;

    public static final int LIST_STACK_DEFAULT_Y = -5;

    /** At this place, the Armour Info HUD is on the right of the hotbar. */
    public static final int ARMOUR_INFO_HUD_DEFAULT_X = 0;

    public static final int ARMOUR_INFO_HUD_DEFAULT_Y = 0;

    /** The numbers above the icons. A constant in a config class would become a setting. */
    public static final String ARMOUR_INFO_HUD_NUMBERS_LINE = "numbers";

    /** Percent of other text. Two numbers of four digits still fit next to each other. */
    public static final int ARMOUR_INFO_HUD_DEFAULT_NUMBER_SIZE = 75;

    /** Wraps a long list of enchantments into about three short lines. */
    public static final int ENCHANT_INFO_HUD_DEFAULT_MAX_WIDTH = 140;

    public static final int DATE_TIME_HUD_DEFAULT_X = -86;
    public static final int DATE_TIME_HUD_DEFAULT_Y = 5;

    public static final int FISHING_HUD_DEFAULT_X = 0;
    public static final int FISHING_HUD_DEFAULT_Y = 56;

    public static final int MOTION_HUD_DEFAULT_X = -5;
    public static final int MOTION_HUD_DEFAULT_Y = 134;

    public static final int NETWORK_HUD_MIN_PING_TICK_INTERVAL = 1;
    public static final int NETWORK_HUD_MAX_PING_TICK_INTERVAL = 20;
    public static final int NETWORK_HUD_DEFAULT_PING_TICK_INTERVAL = 10;
    public static final int NETWORK_HUD_MIN_PING_INTERVALS_TRACKED = 1;
    public static final int NETWORK_HUD_MAX_PING_INTERVALS_TRACKED = 30;
    public static final int NETWORK_HUD_DEFAULT_PING_INTERVALS_TRACKED = 3;
    public static final int NETWORK_HUD_MIN_TPS_INTERVALS_TRACKED = 1;
    public static final int NETWORK_HUD_MAX_TPS_INTERVALS_TRACKED = 30;
    public static final int NETWORK_HUD_DEFAULT_TPS_INTERVALS_TRACKED = 3;

    public static final int PERFORMANCE_HUD_DEFAULT_X = 5;
    public static final int PERFORMANCE_HUD_DEFAULT_Y = 110;

    public static final int NETWORK_HUD_DEFAULT_X = 5;
    public static final int NETWORK_HUD_DEFAULT_Y = 110;

    public static final int POSITION_HUD_DEFAULT_X = 5;
    public static final int POSITION_HUD_DEFAULT_Y = 5;

    public static final int REACH_HUD_DEFAULT_X = 0;
    public static final int REACH_HUD_DEFAULT_Y = 23;

    public static final int STATUS_EFFECT_HUD_DEFAULT_X = 5;
    public static final int STATUS_EFFECT_HUD_DEFAULT_Y = 110;

    public static final int TOGGLE_SPRINT_HUD_DEFAULT_X = 5;
    public static final int TOGGLE_SPRINT_HUD_DEFAULT_Y = -5;

    /** At this place, the Enchant Info HUD is on the right of the Position HUD. */
    public static final int ENCHANT_INFO_HUD_DEFAULT_X = 102;

    public static final int ENCHANT_INFO_HUD_DEFAULT_Y = 5;

    public static final int KEYSTROKES_HUD_DEFAULT_X = -5;
    public static final int KEYSTROKES_HUD_DEFAULT_Y = 5;
    public static final int KEYSTROKES_HUD_MIN_KEY_BACKDROP_OPACITY = 0;
    public static final int KEYSTROKES_HUD_MAX_KEY_BACKDROP_OPACITY = 255;
    public static final int KEYSTROKES_HUD_DEFAULT_KEY_BACKDROP_OPACITY = 100;

    /**
     * The Keystrokes HUD's own padding override, on by default. With 21-pixel keys it makes the
     * space bar and the clicks row 69 wide and both mouse buttons 33 wide, so every label is
     * centred exactly. The global padding is 2, which leaves LMB one pixel off-centre.
     */
    public static final int KEYSTROKES_HUD_DEFAULT_KEY_PADDING = 3;

    public static final int ITEM_LOG_HUD_DEFAULT_X = -86;
    public static final int ITEM_LOG_HUD_DEFAULT_Y = 44;
    public static final int ITEM_LOG_HUD_MIN_SCALE_PERCENT = 50;
    public static final int ITEM_LOG_HUD_MAX_SCALE_PERCENT = 300;
    public static final int ITEM_LOG_HUD_DEFAULT_SCALE_PERCENT = 100;
    public static final int ITEM_LOG_HUD_MIN_FADE_SECONDS = 1;
    public static final int ITEM_LOG_HUD_MAX_FADE_SECONDS = 30;
    public static final int ITEM_LOG_HUD_DEFAULT_FADE_SECONDS = 5;
    public static final int ITEM_LOG_HUD_MIN_MAX_ENTRIES = 1;
    public static final int ITEM_LOG_HUD_MAX_MAX_ENTRIES = 20;
    public static final int ITEM_LOG_HUD_DEFAULT_MAX_ENTRIES = 6;

    public static final int WAYPOINT_DEFAULT_WORLD_CENTRE_COLOUR = 0xFFFFFF;
    public static final int WAYPOINT_MIN_LABEL_SCALE_PERCENT = 50;
    public static final int WAYPOINT_MAX_LABEL_SCALE_PERCENT = 200;
    public static final int WAYPOINT_DEFAULT_LABEL_SCALE_PERCENT = 100;

    private ConfigDefaults() {}
}
