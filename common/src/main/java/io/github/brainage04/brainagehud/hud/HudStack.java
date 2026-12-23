package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.ConfigDefaults;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.brainagehud.util.InventoryCounter;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

/**
 * Entities, Food and Projectiles, one above the other and equally wide. An element that the player
 * puts somewhere else leaves the stack. A list that does not fit gets shorter, and says by how
 * much.
 *
 * <p>The lowest list is drawn first, and measures the others for it.
 */
final class HudStack {
    enum EnumMember {
        ENTITIES,
        FOOD,
        PROJECTILES;

        private static final EnumMember[] ALL = values();

        private IStackedHudElement<?> element;
        private int width;
        private int lineCount;
        private int shownLines;

        /** Entities makes room first, then Food, wherever they are in the stack. */
        int leaveOutOrder() {
            return switch (this) {
                case ENTITIES -> 2;
                case FOOD -> 1;
                case PROJECTILES -> 0;
            };
        }

        private CoreSettings settings() {
            return switch (this) {
                case FOOD -> getConfig().foodHudConfig.coreSettings;
                case ENTITIES -> getConfig().entityHudConfig.coreSettings;
                case PROJECTILES -> getConfig().projectileHudConfig.coreSettings;
            };
        }

        boolean isStacked() {
            final CoreSettings settings = this.settings();
            return settings.enabled
                    && settings.x == ConfigDefaults.LIST_STACK_DEFAULT_X
                    && settings.y == ConfigDefaults.LIST_STACK_DEFAULT_Y
                    && settings.elementAnchor == EnumElementAnchor.BOTTOM_RIGHT;
        }

        private int height() {
            return this.isStacked() && this.shownLines > 0
                    ? HudSpace.boxHeight(this.settings(), this.shownLines)
                    : 0;
        }
    }

    /** A title, one entry and the count of the others. */
    private static final int LEAST_LINES = 3;

    private static final String ELLIPSIS = "\u2026";

    /** Where the stack ends, above the Armour Info HUD if that is under it. */
    private static int bottom;

    private HudStack() {}

    /** Takes the size of a list, and says how many of its lines there is room for. */
    static int shownLines(final EnumMember member, final int width, final int lineCount) {
        member.width = width;
        member.lineCount = lineCount;
        if (isLowest(member)) {
            measureAbove(member);
        }
        layOut();
        return member.shownLines;
    }

    /** Where the size of {@code member} comes from while a list below it is drawn. */
    static void setElement(final EnumMember member, final IStackedHudElement<?> element) {
        member.element = element;
    }

    private static boolean isLowest(final EnumMember member) {
        for (int i = member.ordinal() + 1; i < EnumMember.ALL.length; i++) {
            if (EnumMember.ALL[i].isStacked()) {
                return false;
            }
        }
        return true;
    }

    private static void measureAbove(final EnumMember member) {
        for (int i = 0; i < member.ordinal(); i++) {
            final EnumMember other = EnumMember.ALL[i];
            if (other.isStacked() && other.element != null) {
                final NumberLines lines = other.element.allLines();
                other.width = lines.size() == 0 ? 0 : lines.width();
                other.lineCount = lines.size();
            }
        }
    }

    static int width() {
        int width = 0;
        for (EnumMember member : EnumMember.ALL) {
            if (member.isStacked() && member.shownLines > 0) {
                width = Math.max(width, member.width);
            }
        }
        return width;
    }

    /** The name, cut so that a list takes at most a quarter of the screen. */
    static String fit(final EnumMember member, final String name) {
        if (!member.isStacked()) {
            return name;
        }
        final Font font = Minecraft.getInstance().font;
        final int width =
                HudRenderer.getScaledWidth() / 4
                        - HudRendererLib.getPadding(member.settings()) * 4
                        - InventoryCounter.roomForCount(font);
        return font.width(name) <= width
                ? name
                : font.plainSubstrByWidth(name, width - font.width(ELLIPSIS)).strip() + ELLIPSIS;
    }

    /** What to add to the Y setting of a list to put it at its place in the stack. */
    static int shift(final EnumMember member) {
        int below = 0;
        for (int i = EnumMember.ALL.length - 1; EnumMember.ALL[i] != member; i--) {
            below += EnumMember.ALL[i].height();
        }
        return bottom - below - HudRenderer.getScaledHeight() - member.settings().y;
    }

    private static void layOut() {
        for (EnumMember member : EnumMember.ALL) {
            member.shownLines = member.isStacked() ? member.lineCount : 0;
        }
        int room = room();
        final EnumMember food = EnumMember.FOOD;
        final EnumMember projectiles = EnumMember.PROJECTILES;
        while (food.height() + projectiles.height() > room) {
            final EnumMember longer = projectiles.shownLines > food.shownLines ? projectiles : food;
            if (longer.shownLines > LEAST_LINES) {
                longer.shownLines--;
            } else if (food.shownLines > 0) {
                food.shownLines = 0;
            } else {
                projectiles.shownLines = 0;
            }
        }
        final EnumMember entities = EnumMember.ENTITIES;
        room -= food.height() + projectiles.height();
        while (entities.height() > room) {
            entities.shownLines = entities.shownLines > LEAST_LINES ? entities.shownLines - 1 : 0;
        }
    }

    /** The height between the elements above and below the stack. */
    private static int room() {
        final CoreSettings settings = EnumMember.PROJECTILES.settings();
        final int padding = HudRendererLib.getPadding(settings);
        final int right = HudRenderer.getScaledWidth() + ConfigDefaults.LIST_STACK_DEFAULT_X;
        int widest = 0;
        for (EnumMember member : EnumMember.ALL) {
            if (member.isStacked()) {
                widest = Math.max(widest, member.width);
            }
        }
        final int left = right - widest - padding * 4;
        bottom = HudRenderer.getScaledHeight() + ConfigDefaults.LIST_STACK_DEFAULT_Y;
        final CoreSettings armourSettings = getConfig().armourInfoHudConfig.coreSettings;
        final ElementCorners armour = shown(armourSettings);
        // the padding of the armour may reach into that of the lists unless a backdrop fills it
        final int shared =
                HudRendererLib.getOpacity(armourSettings) == 0
                        ? HudRendererLib.getPadding(armourSettings) * 2
                        : 0;
        if (armour != null
                && armour.right - shared > left
                && armour.left < right
                && isLow(armour)) {
            bottom = armour.top;
        }
        final CoreSettings keystrokes = getConfig().keystrokesHudConfig.coreSettings;
        final ElementCorners keys = shown(keystrokes);
        int top = 0;
        // its own place: when the game's HUD moves the keys, the lists keep their size
        if (keys != null
                && keys.right - keystrokes.shiftX > left
                && keys.left - keystrokes.shiftX < right
                && !isLow(keys)) {
            top = keys.bottom - keystrokes.shiftY;
        }
        return Math.max(0, bottom - top);
    }

    private static boolean isLow(final ElementCorners corners) {
        return corners.top + corners.bottom > HudRenderer.getScaledHeight();
    }

    private static ElementCorners shown(final CoreSettings settings) {
        final ElementCorners corners = HudSpace.corners(settings);
        return settings.enabled && corners != null && corners.right > corners.left ? corners : null;
    }
}
