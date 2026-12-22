package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.ReachHudConfig;
import io.github.brainage04.brainagehud.util.FixedNumbers;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.TextList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

public class ReachHud implements IBasicCoreHudElement<ReachHudConfig> {
    private static final String WIDEST_COORDINATE = "-999";

    private TextList cachedLines = new TextList();
    private boolean attackWasDown;
    private boolean wasClickMode;

    @Override
    public TextList getLines() {
        final ReachHudConfig config = this.getElementConfig();
        if (!config.updateOnAttackClick) {
            this.wasClickMode = false;
            this.attackWasDown = false;
            return this.calculateLines(config);
        }

        final boolean attackDown = Minecraft.getInstance().options.keyAttack.isDown();
        if (!this.wasClickMode || attackDown && !this.attackWasDown) {
            this.cachedLines = this.calculateLines(config);
        }

        this.attackWasDown = attackDown;
        this.wasClickMode = true;
        return this.cachedLines;
    }

    private TextList calculateLines(final ReachHudConfig config) {
        final TextList lines = new TextList();

        final Minecraft client = Minecraft.getInstance();
        if (client.getCameraEntity() == null) {
            return lines;
        }
        final LocalPlayer player = client.player;
        if (player == null) {
            return lines;
        }
        final ClientLevel world = client.level;
        if (world == null) {
            return lines;
        }

        final HitResult hitResult = client.hitResult;
        if (hitResult == null) {
            return lines;
        }

        if (hitResult.getType() != HitResult.Type.MISS) {
            final double range =
                    Math.max(player.blockInteractionRange(), player.entityInteractionRange());
            reserveCoordinates(player, Mth.ceil(range));
            if (hitResult.getType() == HitResult.Type.BLOCK) {
                final BlockHitResult blockHitResult = (BlockHitResult) hitResult;
                final Block block = world.getBlockState(blockHitResult.getBlockPos()).getBlock();

                if (block != null && block != Blocks.AIR) {
                    if (config.showName) {
                        lines.add(block.getName().getString());
                    }

                    if (config.showCoordinates) {
                        lines.add(
                                FixedNumbers.line(
                                        blockHitResult.getBlockPos().toShortString(),
                                        WIDEST_COORDINATE));
                    }
                }
            } else if (hitResult.getType() == HitResult.Type.ENTITY) {
                final EntityHitResult entityHitResult = (EntityHitResult) hitResult;
                final Entity entity = entityHitResult.getEntity();

                if (config.showName) {
                    lines.add(entity.getName().getString());
                }

                if (config.showCoordinates) {
                    lines.add(
                            FixedNumbers.line(
                                    entity.blockPosition().toShortString(), WIDEST_COORDINATE));
                }
            }

            lines.add(
                    FixedNumbers.line(
                            "%s blocks"
                                    .formatted(
                                            MathUtils.roundDecimalPlaces(
                                                    player.getEyePosition()
                                                            .distanceTo(hitResult.getLocation()),
                                                    config.decimalPlaces)),
                            MathUtils.roundDecimalPlaces(range, config.decimalPlaces)));
        }

        return lines;
    }

    /** Widens the coordinates before a target needs it, for everything the player can reach. */
    private static void reserveCoordinates(final LocalPlayer player, final int range) {
        final BlockPos feet = player.blockPosition();
        for (Direction.Axis axis : Direction.Axis.VALUES) {
            final int coordinate = feet.get(axis);
            FixedNumbers.columnWidth(Integer.toString(coordinate - range), WIDEST_COORDINATE);
            FixedNumbers.columnWidth(Integer.toString(coordinate + range), WIDEST_COORDINATE);
        }
    }

    @Override
    public ReachHudConfig getElementConfig() {
        return getConfig().reachHudConfig;
    }
}
