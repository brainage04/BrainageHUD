package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.ReachHudConfig;
import io.github.brainage04.brainagehud.util.MathUtils;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.EnumVanillaHudLayer;
import io.github.brainage04.hudrendererlib.util.LayerInfo;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
        final NumberLines lines = new NumberLines(config.coreSettings);

        final Minecraft client = Minecraft.getInstance();
        final LocalPlayer player = client.player;
        final ClientLevel world = client.level;
        final HitResult hitResult = client.hitResult;
        if (client.getCameraEntity() == null
                || player == null
                || world == null
                || hitResult == null
                || hitResult.getType() == HitResult.Type.MISS) {
            return lines.build();
        }

        final double range =
                Math.max(player.blockInteractionRange(), player.entityInteractionRange());
        if (hitResult instanceof BlockHitResult blockHitResult) {
            final BlockPos target = blockHitResult.getBlockPos();
            final Block block = world.getBlockState(target).getBlock();
            if (block != Blocks.AIR) {
                addTarget(lines, config, block.getName(), target, player, range);
            }
        } else if (hitResult instanceof EntityHitResult entityHitResult) {
            final Entity entity = entityHitResult.getEntity();
            addTarget(lines, config, entity.getName(), entity.blockPosition(), player, range);
        }

        lines.line("distance")
                .value(
                        MathUtils.roundDecimalPlaces(
                                player.getEyePosition().distanceTo(hitResult.getLocation()),
                                config.decimalPlaces),
                        MathUtils.roundDecimalPlaces(range, config.decimalPlaces))
                .text(" blocks");
        return lines.build();
    }

    private static void addTarget(
            final NumberLines lines,
            final ReachHudConfig config,
            final Component name,
            final BlockPos target,
            final LocalPlayer player,
            final double range) {
        if (config.showName) {
            lines.line("name").text(name.getString());
        }
        if (config.showCoordinates) {
            final NumberLines.Line line = lines.line("coordinates");
            for (Direction.Axis axis : Direction.Axis.VALUES) {
                line.text(axis == Direction.Axis.X ? "" : ", ")
                        .value(
                                Integer.toString(target.get(axis)),
                                widestInReach(player.blockPosition().get(axis), Mth.ceil(range)));
            }
        }
    }

    private static String widestInReach(final int feet, final int range) {
        final String lowest = Integer.toString(feet - range);
        final String highest = Integer.toString(feet + range);
        return lowest.length() > highest.length() ? lowest : highest;
    }

    /** The bobber's lines stay when there is only room for one of both. */
    @Override
    public int leaveOutOrder() {
        return 1;
    }

    @Override
    public boolean startsBelowCrosshair() {
        return true;
    }

    /** Under the crosshair, so that the bar of the attack indicator is drawn over the padding. */
    @Override
    public LayerInfo getLayerInfo() {
        return new LayerInfo(EnumVanillaHudLayer.CROSSHAIR, true);
    }

    @Override
    public ReachHudConfig getElementConfig() {
        return getConfig().reachHudConfig;
    }
}
