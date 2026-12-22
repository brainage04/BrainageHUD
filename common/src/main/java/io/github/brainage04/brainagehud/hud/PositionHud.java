package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;
import static io.github.brainage04.brainagehud.util.MathUtils.roundDecimalPlaces;

import io.github.brainage04.brainagehud.config.hud.basic.PositionHudConfig;
import io.github.brainage04.brainagehud.util.FixedNumbers;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.lighting.LightEngine;

public class PositionHud implements IBasicCoreHudElement<PositionHudConfig> {
    private static final float FULL_TURN_DEGREES = 360.0F;
    private static final float HALF_TURN_DEGREES = 180.0F;
    private static final float QUARTER_TURN_DEGREES = 90.0F;

    private static final int WIDEST_TRUE_YAW = -9999;
    private static final String WIDEST_IN_SECTION = Integer.toString(SectionPos.SECTION_MAX_INDEX);
    private static final String WIDEST_SIMULATION_DISTANCE = "32";
    private static final String WIDEST_LIGHT = Integer.toString(LightEngine.MAX_LEVEL);

    private static final double FIVE_DIGITS = 99_999;

    /** The columns fit five digits, and one more from the first time the player goes further. */
    private double farthestCoordinate = FIVE_DIGITS;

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
        final TextList lines = new TextList();

        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return lines;
        }

        if (this.getElementConfig().showPosition) {
            String x =
                    "X: %s"
                            .formatted(
                                    roundDecimalPlaces(
                                            player.getX(),
                                            this.getElementConfig().positionDecimalPlaces));
            String y =
                    "Y: %s"
                            .formatted(
                                    roundDecimalPlaces(
                                            player.getY(),
                                            this.getElementConfig().positionDecimalPlaces));
            String z =
                    "Z: %s"
                            .formatted(
                                    roundDecimalPlaces(
                                            player.getZ(),
                                            this.getElementConfig().positionDecimalPlaces));

            if (this.getElementConfig().showChunkPosition) {
                x += " [%d]".formatted(SectionPos.sectionRelative(player.blockPosition().getX()));
                y += " [%d]".formatted(SectionPos.sectionRelative(player.blockPosition().getY()));
                z += " [%d]".formatted(SectionPos.sectionRelative(player.blockPosition().getZ()));
            }

            this.farthestCoordinate =
                    Math.max(
                            this.farthestCoordinate,
                            Math.max(Math.abs(player.getX()), Math.abs(player.getZ())));
            final String widest =
                    roundDecimalPlaces(
                            -this.farthestCoordinate,
                            this.getElementConfig().positionDecimalPlaces);
            lines.add(FixedNumbers.line(x, widest, WIDEST_IN_SECTION));
            lines.add(FixedNumbers.line(y, widest, WIDEST_IN_SECTION));
            lines.add(FixedNumbers.line(z, widest, WIDEST_IN_SECTION));
        }

        final var levelExtractor = Minecraft.getInstance().levelExtractor;

        if (this.getElementConfig().cCounter) {
            // Matches LevelExtractor.sectionStatistics(): its ViewArea is the vanilla C-counter
            // denominator.
            final var viewArea = Minecraft.getInstance().levelRenderer.viewArea();
            if (viewArea != null) {
                final int completedChunks = levelExtractor.countRenderedSections();
                final int totalChunks = viewArea.size();

                lines.add(
                        FixedNumbers.line(
                                "C: %d/%d%s"
                                        .formatted(
                                                completedChunks,
                                                totalChunks,
                                                Minecraft.getInstance().smartCull ? " (s)" : ""),
                                Integer.toString(totalChunks)));
            }
        }

        if (this.getElementConfig().eCounter) {
            lines.add(
                    FixedNumbers.line(
                            levelExtractor.entityStatistics(),
                            EntityHud.WIDEST_COUNT,
                            EntityHud.WIDEST_COUNT,
                            WIDEST_SIMULATION_DISTANCE));
        }

        if (this.getElementConfig().showDirection) {
            final Entity entity = Minecraft.getInstance().getCameraEntity();
            if (entity == null) {
                return lines;
            }

            final float yaw = Mth.wrapDegrees(entity.getYRot());

            String yawString = getYawString(yaw);

            final float pitch = Mth.wrapDegrees(entity.getXRot());

            if (this.getElementConfig().showRotation
                    && (!this.getElementConfig().rotationOnlyWithFarmingTool
                            || isFarmingTool(player.getMainHandItem()))) {
                yawString +=
                        " (%s / %s)"
                                .formatted(
                                        roundDecimalPlaces(
                                                yaw, this.getElementConfig().rotationDecimalPlaces),
                                        roundDecimalPlaces(
                                                pitch,
                                                this.getElementConfig().rotationDecimalPlaces));
                // the stored yaw keeps winding past ±180 as the player turns
                final float trueYaw = entity.getYRot();
                if (this.getElementConfig().showTrueYaw
                        && (trueYaw < -HALF_TURN_DEGREES || trueYaw >= HALF_TURN_DEGREES)) {
                    yawString +=
                            " [%s]"
                                    .formatted(
                                            roundDecimalPlaces(
                                                    trueYaw,
                                                    this.getElementConfig().rotationDecimalPlaces));
                }
            }

            lines.add(
                    FixedNumbers.line(
                            yawString,
                            roundDecimalPlaces(
                                    -HALF_TURN_DEGREES,
                                    this.getElementConfig().rotationDecimalPlaces),
                            roundDecimalPlaces(
                                    -QUARTER_TURN_DEGREES,
                                    this.getElementConfig().rotationDecimalPlaces),
                            roundDecimalPlaces(
                                    WIDEST_TRUE_YAW,
                                    this.getElementConfig().rotationDecimalPlaces)));
        }

        if (this.getElementConfig().showLight) {
            final ClientLevel level = Minecraft.getInstance().level;
            if (level == null) {
                return lines;
            }

            lines.add(
                    FixedNumbers.line(
                            "Light: %s sky, %s block"
                                    .formatted(
                                            level.getBrightness(
                                                    LightLayer.SKY, player.blockPosition()),
                                            level.getBrightness(
                                                    LightLayer.BLOCK, player.blockPosition())),
                            WIDEST_LIGHT));
        }

        if (this.getElementConfig().showBiome) {
            final ClientLevel level = Minecraft.getInstance().level;
            if (level == null) {
                return lines;
            }

            final Holder<Biome> biome = level.getBiome(player.blockPosition());

            biome.unwrapKey()
                    .ifPresent(
                            biomeRegistryKey ->
                                    lines.add(
                                            Component.literal("Biome: ")
                                                    .append(
                                                            Component.translatable(
                                                                    "biome.%s.%s"
                                                                            .formatted(
                                                                                    biomeRegistryKey
                                                                                            .identifier()
                                                                                            .getNamespace(),
                                                                                    biomeRegistryKey
                                                                                            .identifier()
                                                                                            .getPath())))));
        }

        return lines;
    }

    @Override
    public PositionHudConfig getElementConfig() {
        return getConfig().positionHudConfig;
    }
}
