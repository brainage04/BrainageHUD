package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;
import static io.github.brainage04.brainagehud.util.MathUtils.roundDecimalPlaces;

import io.github.brainage04.brainagehud.config.hud.basic.PositionHudConfig;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumNumberSpacing;
import io.github.brainage04.hudrendererlib.config.core.EnumTextAlignment;
import io.github.brainage04.hudrendererlib.config.overrides.custom.LineSettings;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.lighting.LightEngine;
import org.jetbrains.annotations.Nullable;

public class PositionHud implements IBasicCoreHudElement<PositionHudConfig> {
    private static final float FULL_TURN_DEGREES = 360.0F;
    private static final float HALF_TURN_DEGREES = 180.0F;
    private static final float QUARTER_TURN_DEGREES = 90.0F;

    private static final int WIDEST_COORDINATE = -99_999;
    private static final int WIDEST_TRUE_YAW = -9999;
    private static final String WIDEST_SECTIONS = "9999";
    private static final String WIDEST_LIGHT = Integer.toString(LightEngine.MAX_LEVEL);
    private static final String WIDEST_DIRECTION = "NW ";
    private static final String WIDEST_AXES = "(-X, -Z)";

    // LevelExtractor.java:619-632 and 635-639 (26.3)
    static final Pattern SECTION_STATISTICS =
            Pattern.compile("C: (?<rendered>\\p{Nd}+)/(?<total>\\p{Nd}+).* ?D: .*");
    private static final Pattern ENTITY_STATISTICS =
            Pattern.compile("E: (?<rendered>\\p{Nd}+)/(?<total>\\p{Nd}+), SD: (?<simulation>.*)");

    private static final float YAW_SECTOR_DEGREES = 45.0F;
    private static final float YAW_SECTOR_OFFSET_DEGREES = 22.5F;

    // Minecraft yaw 0 faces south (+Z) and increases clockwise: 90 is west, 180/-180 north, -90
    // east
    private static final String[] YAW_LABEL = {
        "S (+Z)",
        "SW (-X, +Z)",
        "W (-X)",
        "NW (-X, -Z)",
        "N (-Z)",
        "NE (+X, -Z)",
        "E (+X)",
        "SE (+X, +Z)"
    };

    public static String getYawString(final float yaw) {
        final float wrapped =
                ((yaw + YAW_SECTOR_OFFSET_DEGREES) % FULL_TURN_DEGREES + FULL_TURN_DEGREES)
                        % FULL_TURN_DEGREES;

        return YAW_LABEL[(int) (wrapped / YAW_SECTOR_DEGREES)];
    }

    /**
     * Words in the names of Hypixel SkyBlock's farming tools, which are not vanilla axes or hoes.
     */
    private static final Pattern FARMING_TOOL_NAME =
            Pattern.compile("\\b(axe|hoe|chopper|dicer|cutter|knife)\\b", Pattern.CASE_INSENSITIVE);

    private static boolean isFarmingTool(final ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.is(ItemTags.AXES) || stack.is(ItemTags.HOES)) {
            return true;
        }
        return isFarmingToolName(stack.getHoverName().getString());
    }

    /** Whole words only, so that a pickaxe does not count as an axe. */
    static boolean isFarmingToolName(final String name) {
        return FARMING_TOOL_NAME.matcher(name).find();
    }

    @Override
    public TextList getLines() {
        final PositionHudConfig config = this.getElementConfig();
        final NumberLines lines = new NumberLines(config.coreSettings);

        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return lines.build();
        }

        if (config.showPosition) {
            this.addAxis(lines, "X: ", player.getX(), player.blockPosition().getX());
            this.addAxis(lines, "Y: ", player.getY(), player.blockPosition().getY());
            this.addAxis(lines, "Z: ", player.getZ(), player.blockPosition().getZ());
        }

        final var levelExtractor = Minecraft.getInstance().levelExtractor;

        if (config.cCounter) {
            addSectionStatistics(lines, levelExtractor.sectionStatistics());
        }

        if (config.eCounter) {
            final Matcher counts = ENTITY_STATISTICS.matcher(levelExtractor.entityStatistics());
            if (counts.matches()) {
                lines.line("entities")
                        .label(
                                "E: %s/%s%s "
                                        .formatted(
                                                counts.group("rendered"),
                                                counts.group("total"),
                                                this.isAtEdges() ? "" : ","))
                        .leastGap(1)
                        .text("SD: " + counts.group("simulation"));
            }
        }

        if (config.showDirection) {
            final Entity entity = Minecraft.getInstance().getCameraEntity();
            if (entity == null) {
                return lines.build();
            }
            this.addDirection(lines, entity, player.getMainHandItem());
        }

        final ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return lines.build();
        }

        if (config.showLight) {
            final String end = this.isAtEdges() ? " sky " : " sky, ";
            this.pair(
                            lines,
                            "light",
                            "Light:",
                            this.filled(brightness(level, LightLayer.SKY, player), WIDEST_LIGHT)
                                    + end,
                            WIDEST_LIGHT + end)
                    .leastGap(1)
                    .value(brightness(level, LightLayer.BLOCK, player), WIDEST_LIGHT)
                    .text(" block");
        }

        final Component biome =
                config.showBiome
                        ? level.getBiome(player.blockPosition())
                                .unwrapKey()
                                .map(ResourceKey::identifier)
                                .map(id -> Component.translatable(id.toLanguageKey("biome")))
                                .orElse(null)
                        : null;
        if (biome == null) {
            return lines.build();
        }
        final int ownWidth = this.addBiome(lines, biome);
        final TextList list = lines.build();
        config.coreSettings.ownWidth = ownWidth;
        return list;
    }

    /**
     * The label only stands beside a name that leaves it room, so a long name never makes the
     * element wider than the name itself needs. Returns the width that the element needs.
     */
    private int addBiome(final NumberLines lines, final Component biome) {
        final Font font = Minecraft.getInstance().font;
        final CoreSettings coreSettings = this.getElementConfig().coreSettings;
        final LineSettings settings = coreSettings.elementOverrides.lines();
        final Component label =
                Component.translatable("hud.brainagehud.position.biome").append(" ");
        final int gap =
                settings.gap("biome") == LineSettings.DEFAULT_GAP
                        ? NumberLines.EDGE_GAP_SPACES
                        : settings.gap("biome");
        final int needed = font.width(label) + font.width(" ") * (gap - 1) + font.width(biome);
        final int width = lines.size() == 0 ? needed : lines.width();
        if (settings.showsName("biome") && needed <= Math.max(width, coreSettings.stackWidth)) {
            lines.line("biome").label(label).text(biome);
        } else {
            // an empty label puts the name at the right edge
            lines.line("biomeAlone").label("").leastGap(1).text(biome);
        }
        return needed <= width ? width : Math.max(width, font.width(biome));
    }

    private boolean isAtEdges() {
        return HudRendererLib.getTextAlignment(this.getElementConfig().coreSettings)
                == EnumTextAlignment.EDGES;
    }

    /**
     * Starts a line with {@code left} at its left edge, behind the name if the player shows that.
     * What the caller adds goes to the right edge. The line has a name of its own in NumberLines,
     * where hiding the name of a line hides everything at the left edge.
     */
    private NumberLines.Line pair(
            final NumberLines lines,
            final String line,
            final String name,
            final String left,
            final String widestLeft) {
        final LineSettings settings = this.getElementConfig().coreSettings.elementOverrides.lines();
        final String start =
                settings.showsName(line) ? name + " ".repeat(Math.max(1, settings.gap(line))) : "";
        return lines.line(line + "Pair").label(start + left, start + widestLeft);
    }

    /** NumberLines gives leading zeros only to the values behind a label. */
    private String filled(final String number, final String widest) {
        return HudRendererLib.getNumberSpacing(this.getElementConfig().coreSettings)
                        == EnumNumberSpacing.FILL
                ? NumberLines.fill(number, widest.length())
                : number;
    }

    private void addAxis(
            final NumberLines lines,
            final String label,
            final double position,
            final int blockPosition) {
        final PositionHudConfig config = this.getElementConfig();
        final NumberLines.Line line =
                lines.line("position")
                        .label(label)
                        .leastGap(1)
                        .value(
                                roundDecimalPlaces(position, config.positionDecimalPlaces),
                                roundDecimalPlaces(
                                        WIDEST_COORDINATE, config.positionDecimalPlaces));
        if (config.showChunkPosition) {
            line.text(" [%02d]".formatted(SectionPos.sectionRelative(blockPosition)));
        }
    }

    /**
     * Mods that replace the terrain renderer, such as Sodium, report their own counts here.
     * Sodium's total changes while chunks load.
     */
    private static void addSectionStatistics(
            final NumberLines lines, final @Nullable String statistics) {
        final Matcher counts =
                SECTION_STATISTICS.matcher(Objects.requireNonNullElse(statistics, ""));
        if (counts.matches()) {
            lines.line("sections")
                    .label("C: ")
                    .value(counts.group("rendered"), WIDEST_SECTIONS)
                    .text("/")
                    .value(counts.group("total"), WIDEST_SECTIONS);
        }
    }

    private void addDirection(
            final NumberLines lines, final Entity entity, final ItemStack heldItem) {
        final PositionHudConfig config = this.getElementConfig();
        final int places = config.rotationDecimalPlaces;
        final float yaw = Mth.wrapDegrees(entity.getYRot());
        final String direction = getYawString(yaw);
        final int axes = direction.indexOf('(');
        this.pair(lines, "facing", "Facing:", direction.substring(0, axes), WIDEST_DIRECTION)
                .value(direction.substring(axes), WIDEST_AXES);
        if (!config.showRotation
                || config.rotationOnlyWithFarmingTool && !isFarmingTool(heldItem)) {
            return;
        }
        final String end = this.isAtEdges() ? " " : " / ";
        final String widestYaw = roundDecimalPlaces(-HALF_TURN_DEGREES, places);
        String left = this.filled(roundDecimalPlaces(yaw, places), widestYaw);
        String widestLeft = widestYaw;
        if (config.showTrueYaw) {
            final String widestTrueYaw = roundDecimalPlaces(WIDEST_TRUE_YAW, places);
            widestLeft += " [" + widestTrueYaw + "]";
            // the stored yaw keeps winding past ±180 as the player turns
            final float trueYaw = entity.getYRot();
            if (trueYaw < -HALF_TURN_DEGREES || trueYaw >= HALF_TURN_DEGREES) {
                left +=
                        " ["
                                + this.filled(roundDecimalPlaces(trueYaw, places), widestTrueYaw)
                                + "]";
            }
        }
        this.pair(lines, "rotation", "Rotation:", left + end, widestLeft + end)
                .value(
                        roundDecimalPlaces(Mth.wrapDegrees(entity.getXRot()), places),
                        roundDecimalPlaces(-QUARTER_TURN_DEGREES, places));
    }

    private static String brightness(
            final ClientLevel level, final LightLayer layer, final LocalPlayer player) {
        return Integer.toString(level.getBrightness(layer, player.blockPosition()));
    }

    @Override
    public boolean listsNamesAndValues() {
        return true;
    }

    @Override
    public PositionHudConfig getElementConfig() {
        return getConfig().positionHudConfig;
    }
}
