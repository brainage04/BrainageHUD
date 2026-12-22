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
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

public class ReachHud implements IBasicCoreHudElement<ReachHudConfig> {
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
            if (hitResult.getType() == HitResult.Type.BLOCK) {
                final BlockHitResult blockHitResult = (BlockHitResult) hitResult;
                final Block block = world.getBlockState(blockHitResult.getBlockPos()).getBlock();

                if (block != null && block != Blocks.AIR) {
                    if (config.showName) {
                        lines.add(block.getName().getString());
                    }

                    if (config.showCoordinates) {
                        lines.add(coordinates(player, blockHitResult.getBlockPos()));
                    }
                }
            } else if (hitResult.getType() == HitResult.Type.ENTITY) {
                final EntityHitResult entityHitResult = (EntityHitResult) hitResult;
                final Entity entity = entityHitResult.getEntity();

                if (config.showName) {
                    lines.add(entity.getName().getString());
                }

                if (config.showCoordinates) {
                    lines.add(coordinates(player, entity.blockPosition()));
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
                            MathUtils.roundDecimalPlaces(range(player), config.decimalPlaces)));
        }

        return lines;
    }

    private static double range(final LocalPlayer player) {
        return Math.max(player.blockInteractionRange(), player.entityInteractionRange());
    }

    /** Each coordinate is as wide as the widest one the player can reach from where they stand. */
    private static Component coordinates(final LocalPlayer player, final BlockPos target) {
        final int range = Mth.ceil(range(player));
        final BlockPos eyes = BlockPos.containing(player.getEyePosition());
        return FixedNumbers.line(
                target.toShortString(),
                widest(eyes.getX(), range),
                widest(eyes.getY(), range),
                widest(eyes.getZ(), range));
    }

    private static String widest(final int centre, final int range) {
        final String lowest = Integer.toString(centre - range);
        final String highest = Integer.toString(centre + range);
        return lowest.length() > highest.length() ? lowest : highest;
    }

    @Override
    public ReachHudConfig getElementConfig() {
        return getConfig().reachHudConfig;
    }
}
