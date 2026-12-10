package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;
import static io.github.brainage04.brainagehud.util.MathUtils.roundDecimalPlaces;

import io.github.brainage04.brainagehud.config.hud.basic.PositionHudConfig;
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

public class PositionHud implements IBasicCoreHudElement<PositionHudConfig> {
    private static final float FULL_TURN_DEGREES = 360.0F;
    private static final float HALF_TURN_DEGREES = 180.0F;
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

            lines.add(x);
            lines.add(y);
            lines.add(z);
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
                        "C: %d/%d%s"
                                .formatted(
                                        completedChunks,
                                        totalChunks,
                                        Minecraft.getInstance().smartCull ? " (s)" : ""));
            }
        }

        if (this.getElementConfig().eCounter) {
            lines.add(levelExtractor.entityStatistics());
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

            lines.add(yawString);
        }

        if (this.getElementConfig().showLight) {
            final ClientLevel level = Minecraft.getInstance().level;
            if (level == null) {
                return lines;
            }

            lines.add(
                    "Light: %s sky, %s block"
                            .formatted(
                                    level.getBrightness(LightLayer.SKY, player.blockPosition()),
                                    level.getBrightness(LightLayer.BLOCK, player.blockPosition())));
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
