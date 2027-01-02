package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.FishingHudConfig;
import io.github.brainage04.brainagehud.shared.HudNumbers;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.EnumVanillaHudLayer;
import io.github.brainage04.hudrendererlib.util.LayerInfo;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidIds;
import net.minecraft.world.level.material.FluidState;

/**
 * The server decides open water ({@code FishingHook.calculateOpenWater}) but never sends the
 * result, so the client's {@link FishingHook#isOpenWaterFishing()} is always {@code true}. This
 * element repeats the server's check against the client's copy of the world instead.
 */
public class FishingHud implements IBasicCoreHudElement<FishingHudConfig> {
    private static final String NOT_IN_WATER = "not in water";
    private static final String OPEN_WATER = "yes";
    private static final String NOT_OPEN_WATER = "no";
    private static final String OPEN_WATER_NEEDS = "Needs 5x5 water, 2 deep, open above";
    private static final String TREASURE_POSSIBLE = "possible";

    // the weight and quality of each entry in vanilla's gameplay/fishing loot table
    private static final int FISH_WEIGHT = 85;
    private static final int FISH_QUALITY = -1;
    private static final int TREASURE_WEIGHT = 5;
    private static final int TREASURE_QUALITY = 2;
    private static final int JUNK_WEIGHT = 10;
    private static final int JUNK_QUALITY = -2;
    // The client's unsynced result cannot be used, and FishingHook.calculateOpenWater's bounds
    // are private (26.3 FishingHook.java:381-385).
    private static final int OPEN_WATER_RADIUS = 2;

    private enum EnumLayer {
        ABOVE_WATER,
        INSIDE_WATER,
        INVALID
    }

    @Override
    public TextList getLines() {
        final NumberLines lines = new NumberLines(this.getElementConfig().coreSettings);

        final LocalPlayer player = Minecraft.getInstance().player;
        final FishingHook hook = player == null ? null : player.fishing;
        if (hook == null) {
            return lines.build();
        }

        final BlockPos hookPos = hook.blockPosition();
        if (!hook.level().getFluidState(hookPos).is(FluidIds.WATER)) {
            lines.line("water").label("Bobber: ").text(NOT_IN_WATER);
            return lines.build();
        }

        final boolean openWater = isOpenWater(hook.level(), hookPos);
        lines.line("water").label("Open water: ").text(openWater ? OPEN_WATER : NOT_OPEN_WATER);
        // vanilla's fishing loot table only rolls treasure for a hook in open water
        if (openWater) {
            lines.line("treasure").label("Treasure: ").text(TREASURE_POSSIBLE);
        } else {
            lines.line("treasure").text(OPEN_WATER_NEEDS);
        }

        final int[] chances = getChances(openWater, getLuck(player));
        lines.line("chances")
                .label("Chances: ")
                .text("Fish ")
                .value(Integer.toString(chances[0]))
                .text("%, Treasure ")
                .value(Integer.toString(chances[1]))
                .text("%, Junk ")
                .value(Integer.toString(chances[2]))
                .text("%");
        return lines.build();
    }

    /**
     * The luck the server rolls the catch with: the rod's Luck of the Sea level plus the player's
     * luck attribute.
     */
    private static float getLuck(final LocalPlayer player) {
        // the rod that cast the bobber, in the hand vanilla checks first
        final ItemStack rod =
                player.getMainHandItem().is(Items.FISHING_ROD)
                        ? player.getMainHandItem()
                        : player.getOffhandItem();
        final int luckOfTheSea =
                player.registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .get(Enchantments.LUCK_OF_THE_SEA)
                        .map(enchantment -> rod.getEnchantments().getLevel(enchantment))
                        .orElse(0);
        return luckOfTheSea + player.getLuck();
    }

    /**
     * The chance of catching fish, treasure and junk, in that order, as whole percentages that add
     * up to 100 (all 0 when every weight is 0, where vanilla catches nothing). Like vanilla's loot
     * pool each entry weighs {@code floor(weight + quality * luck)}, at least 0, and treasure only
     * counts in open water.
     */
    public static int[] getChances(final boolean openWater, final float luck) {
        final int[] weights = {
            getWeight(FISH_WEIGHT, FISH_QUALITY, luck),
            openWater ? getWeight(TREASURE_WEIGHT, TREASURE_QUALITY, luck) : 0,
            getWeight(JUNK_WEIGHT, JUNK_QUALITY, luck)
        };
        final int totalWeight = weights[0] + weights[1] + weights[2];
        final int[] chances = new int[weights.length];
        if (totalWeight == 0) {
            return chances;
        }

        final long[] remainders = new long[weights.length];
        int leftover = HudNumbers.PERCENT_SCALE;
        for (int i = 0; i < weights.length; i++) {
            final long scaled = weights[i] * (long) HudNumbers.PERCENT_SCALE;
            chances[i] = (int) (scaled / totalWeight);
            remainders[i] = scaled % totalWeight;
            leftover -= chances[i];
        }
        for (; leftover > 0; leftover--) {
            int largest = 0;
            for (int i = 1; i < remainders.length; i++) {
                if (remainders[i] > remainders[largest]) {
                    largest = i;
                }
            }
            chances[largest]++;
            remainders[largest] = -1;
        }
        return chances;
    }

    private static int getWeight(final int weight, final int quality, final float luck) {
        return Math.max(Mth.floor(weight + quality * luck), 0);
    }

    /**
     * The client-side equivalent of {@code FishingHook.calculateOpenWater}: the four 5x5 layers
     * from one block below the bobber to two blocks above it must each be entirely water or
     * entirely clear, water must not sit above a clear layer, and the lowest layer must be water.
     */
    public static boolean isOpenWater(final BlockGetter level, final BlockPos hookPos) {
        EnumLayer below = EnumLayer.INVALID;

        for (int dy = -1; dy <= 2; dy++) {
            final EnumLayer layer = getLayer(level, hookPos.offset(0, dy, 0));
            switch (layer) {
                case INVALID -> {
                    return false;
                }
                case ABOVE_WATER -> {
                    if (below == EnumLayer.INVALID) {
                        return false;
                    }
                }
                case INSIDE_WATER -> {
                    if (below == EnumLayer.ABOVE_WATER) {
                        return false;
                    }
                }
            }
            below = layer;
        }

        return true;
    }

    private static EnumLayer getLayer(final BlockGetter level, final BlockPos centre) {
        EnumLayer layer = null;
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int dx = -OPEN_WATER_RADIUS; dx <= OPEN_WATER_RADIUS; dx++) {
            for (int dz = -OPEN_WATER_RADIUS; dz <= OPEN_WATER_RADIUS; dz++) {
                pos.setWithOffset(centre, dx, 0, dz);
                final EnumLayer block = getBlockLayer(level, pos);
                if (layer == null) {
                    layer = block;
                } else if (layer != block) {
                    return EnumLayer.INVALID;
                }
            }
        }

        return layer;
    }

    private static EnumLayer getBlockLayer(final BlockGetter level, final BlockPos pos) {
        final BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.is(Blocks.LILY_PAD)) {
            return EnumLayer.ABOVE_WATER;
        }

        final FluidState fluid = state.getFluidState();
        if (fluid.is(FluidIds.WATER)
                && fluid.isSource()
                && state.getCollisionShape(level, pos).isEmpty()) {
            return EnumLayer.INSIDE_WATER;
        }

        return EnumLayer.INVALID;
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
    public FishingHudConfig getElementConfig() {
        return getConfig().fishingHudConfig;
    }
}
