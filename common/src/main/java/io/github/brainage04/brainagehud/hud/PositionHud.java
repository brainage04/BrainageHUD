package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;
import static io.github.brainage04.brainagehud.util.MathUtils.roundDecimalPlaces;

import io.github.brainage04.brainagehud.config.hud.basic.PositionHudConfig;
import io.github.brainage04.brainagehud.util.OncePerTick;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.EnumTextAlignment;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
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
import org.jetbrains.annotations.Nullable;

public class PositionHud implements IBasicCoreHudElement<PositionHudConfig> {
    private static final float FULL_TURN_DEGREES = 360.0F;
    private static final float HALF_TURN_DEGREES = 180.0F;
    private static final float QUARTER_TURN_DEGREES = 90.0F;

    private static final int WIDEST_COORDINATE = -99_999;
    private static final int WIDEST_TRUE_YAW = -9999;
    private static final String WIDEST_SECTIONS = "9999";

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

    private final OncePerTick<TextList> lines = new OncePerTick<>(this::buildLines);

    // the mouse turns the camera in every frame
    private float lastYaw;
    private float lastPitch;
    private boolean showsRotation;

    @Override
    public TextList getLines() {
        final Entity camera = Minecraft.getInstance().getCameraEntity();
        final PositionHudConfig config = this.getElementConfig();
        if (camera != null
                && config.showDirection
                && (camera.getYRot() != this.lastYaw
                        || this.showsRotation && camera.getXRot() != this.lastPitch)) {
            this.lastYaw = camera.getYRot();
            this.lastPitch = camera.getXRot();
            this.lines.expire();
        }
        return this.lines.get();
    }

    private TextList buildLines() {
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
                final boolean apart =
                        HudRendererLib.getTextAlignment(config.coreSettings)
                                == EnumTextAlignment.EDGES;
                lines.line("entities")
                        .label(
                                "E: %s/%s%s "
                                        .formatted(
                                                counts.group("rendered"),
                                                counts.group("total"),
                                                apart ? "" : ","))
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
            lines.line("light")
                    .label("Light: ")
                    .value(brightness(level, LightLayer.SKY, player))
                    .text(" sky, ")
                    .value(brightness(level, LightLayer.BLOCK, player))
                    .text(" block");
        }

        if (config.showBiome) {
            level.getBiome(player.blockPosition())
                    .unwrapKey()
                    .map(ResourceKey::identifier)
                    .ifPresent(
                            biome ->
                                    lines.line("biome")
                                            .label("Biome: ")
                                            .text(
                                                    Component.translatable(
                                                            biome.toLanguageKey("biome"))));
        }

        return lines.build();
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
        lines.line("facing").label("Facing: ").text(getYawString(yaw));
        this.showsRotation =
                config.showRotation
                        && (!config.rotationOnlyWithFarmingTool || isFarmingTool(heldItem));
        if (!this.showsRotation) {
            return;
        }
        final NumberLines.Line line = lines.line("rotation").label("Rotation: ");
        line.value(roundDecimalPlaces(yaw, places), roundDecimalPlaces(-HALF_TURN_DEGREES, places))
                .text(" / ")
                .value(
                        roundDecimalPlaces(Mth.wrapDegrees(entity.getXRot()), places),
                        roundDecimalPlaces(-QUARTER_TURN_DEGREES, places));
        // the stored yaw keeps winding past ±180 as the player turns
        final float trueYaw = entity.getYRot();
        if (config.showTrueYaw && (trueYaw < -HALF_TURN_DEGREES || trueYaw >= HALF_TURN_DEGREES)) {
            line.text(" [")
                    .value(
                            roundDecimalPlaces(trueYaw, places),
                            roundDecimalPlaces(WIDEST_TRUE_YAW, places))
                    .text("]");
        }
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
