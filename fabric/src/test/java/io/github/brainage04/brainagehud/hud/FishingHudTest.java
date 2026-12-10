package io.github.brainage04.brainagehud.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FishingHudTest {
    private static final BlockPos HOOK = BlockPos.ZERO;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // a headless test loads no tags and leaves the fluid registry unfrozen; binding the water
        // tag (and every other requested tag to empty) and then freezing binds each fluid's tags
        final MappedRegistry<Fluid> fluids = (MappedRegistry<Fluid>) BuiltInRegistries.FLUID;
        fluids.bindAllTagsToEmpty();
        fluids.bindTags(
                Map.of(
                        FluidTags.WATER,
                        List.of(
                                fluids.wrapAsHolder(Fluids.WATER),
                                fluids.wrapAsHolder(Fluids.FLOWING_WATER))));
        fluids.freeze();
    }

    @Test
    void poolFiveWideAndTwoDeepIsOpenWater() {
        final Scene scene = new Scene().fill(-1, 0, Blocks.WATER.defaultBlockState(), 2);

        assertTrue(FishingHud.isOpenWater(scene, HOOK));
    }

    @Test
    void lilyPadsCountAsOpenAbove() {
        final Scene scene =
                new Scene()
                        .fill(-1, 0, Blocks.WATER.defaultBlockState(), 2)
                        .fill(1, 1, Blocks.LILY_PAD.defaultBlockState(), 2);

        assertTrue(FishingHud.isOpenWater(scene, HOOK));
    }

    @Test
    void singleBlockOfWaterIsNotOpenWater() {
        // the reported case: one water block in a hole in the ground
        final Scene scene =
                new Scene()
                        .fill(-1, 0, Blocks.DIRT.defaultBlockState(), 2)
                        .set(HOOK, Blocks.WATER.defaultBlockState());

        assertFalse(FishingHud.isOpenWater(scene, HOOK));
    }

    @Test
    void waterOneBlockDeepIsNotOpenWater() {
        final Scene scene =
                new Scene()
                        .fill(-1, -1, Blocks.STONE.defaultBlockState(), 2)
                        .fill(0, 0, Blocks.WATER.defaultBlockState(), 2);

        assertFalse(FishingHud.isOpenWater(scene, HOOK));
    }

    @Test
    void poolNarrowerThanFiveIsNotOpenWater() {
        final Scene scene =
                new Scene()
                        .fill(-1, 0, Blocks.STONE.defaultBlockState(), 2)
                        .fill(-1, 0, Blocks.WATER.defaultBlockState(), 1);

        assertFalse(FishingHud.isOpenWater(scene, HOOK));
    }

    @Test
    void blockTwoAboveTheBobberBlocksOpenWater() {
        final Scene scene =
                new Scene()
                        .fill(-1, 0, Blocks.WATER.defaultBlockState(), 2)
                        .set(new BlockPos(2, 2, 2), Blocks.OAK_LEAVES.defaultBlockState());

        assertFalse(FishingHud.isOpenWater(scene, HOOK));
    }

    @Test
    void waterAboveAnAirPocketIsNotOpenWater() {
        final Scene scene = new Scene().fill(-1, 2, Blocks.WATER.defaultBlockState(), 2);
        assertTrue(
                FishingHud.isOpenWater(scene, HOOK),
                "water continuing upwards is still open water");

        scene.fill(1, 1, Blocks.AIR.defaultBlockState(), 2);
        assertFalse(FishingHud.isOpenWater(scene, HOOK));
    }

    @Test
    void chancesInOpenWaterWithoutLuckAreTheLootTableWeights() {
        assertArrayEquals(new int[] {85, 5, 10}, FishingHud.getChances(true, 0));
    }

    @Test
    void chancesOutsideOpenWaterLeaveOutTreasure() {
        // fish 85 and junk 10 out of 95: 89.47% and 10.53%, so the leftover point goes to junk
        assertArrayEquals(new int[] {89, 0, 11}, FishingHud.getChances(false, 0));
    }

    @Test
    void luckOfTheSeaThreeShiftsWeightFromFishAndJunkToTreasure() {
        assertArrayEquals(new int[] {85, 11, 4}, FishingHud.getChances(true, 3));
        assertArrayEquals(new int[] {95, 0, 5}, FishingHud.getChances(false, 3));
    }

    @Test
    void chancesAlwaysAddUpToOneHundred() {
        for (int tenths = -100; tenths <= 400; tenths++) {
            for (boolean openWater : new boolean[] {true, false}) {
                final int[] chances = FishingHud.getChances(openWater, tenths / 10.0F);
                assertEquals(
                        100,
                        chances[0] + chances[1] + chances[2],
                        "luck " + tenths / 10.0F + ", open water " + openWater);
            }
        }
    }

    private static final class Scene implements BlockGetter {
        private final Map<BlockPos, BlockState> blocks = new HashMap<>();

        Scene fill(final int fromY, final int toY, final BlockState state, final int radius) {
            for (int y = fromY; y <= toY; y++) {
                for (int x = -radius; x <= radius; x++) {
                    for (int z = -radius; z <= radius; z++) {
                        this.set(new BlockPos(x, y, z), state);
                    }
                }
            }
            return this;
        }

        Scene set(final BlockPos pos, final BlockState state) {
            this.blocks.put(pos, state);
            return this;
        }

        @Override
        public BlockState getBlockState(final BlockPos pos) {
            return this.blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }

        @Override
        public FluidState getFluidState(final BlockPos pos) {
            return this.getBlockState(pos).getFluidState();
        }

        @Override
        public BlockEntity getBlockEntity(final BlockPos pos) {
            return null;
        }

        @Override
        public int getHeight() {
            return 384;
        }

        @Override
        public int getMinY() {
            return -64;
        }
    }
}
