package com.absolutenarwhal.largeoreveins.worldgen;

import com.absolutenarwhal.largeoreveins.veindata.OreVeinConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Scatters a handful of ore gravel blocks on the surface above a vein.
 * Positions are derived from the vein seed and filtered per chunk, so every
 * chunk only writes into itself and the result does not depend on chunk load
 * order.
 */
public final class SurfaceGravelPlacer {
    private static final int MIN_BLOCKS = 2;
    private static final int MAX_BLOCKS = 5;
    private static final int RADIUS = 15;
    private static final int MIN_VEIN_Y = -10;
    private static final long SEED_SALT = 0x47524156454CL;

    private SurfaceGravelPlacer() {}

    public static void placeInChunk(
            Level level,
            LevelChunk chunk,
            OreVeinConfig vein,
            BlockPos origin,
            long veinSeed
    ) {
        if (vein.gravelType() == null || origin.getY() < MIN_VEIN_Y) return;

        // Heightmaps are only meaningful in dimensions with a real sky.
        if (!level.dimensionType().hasSkyLight()) return;

        Block gravel = BuiltInRegistries.BLOCK.get(vein.gravelType());
        if (gravel == null || gravel == Blocks.AIR) return;

        BlockState gravelState = gravel.defaultBlockState();
        Random random = new Random(veinSeed ^ SEED_SALT);
        int count = MIN_BLOCKS + random.nextInt(MAX_BLOCKS - MIN_BLOCKS + 1);

        // Sample distinct positions in a uniform disk around the vein center.
        Set<Long> positions = new HashSet<>();
        int attempts = 0;
        while (positions.size() < count && attempts++ < count * 8) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = Math.sqrt(random.nextDouble()) * RADIUS;

            int x = origin.getX() + Mth.floor(Math.cos(angle) * distance);
            int z = origin.getZ() + Mth.floor(Math.sin(angle) * distance);

            if ((x >> 4) != chunk.getPos().x || (z >> 4) != chunk.getPos().z) continue;

            positions.add(BlockPos.asLong(x, 0, z));
        }

        for (long packed : positions) {
            int x = BlockPos.getX(packed);
            int z = BlockPos.getZ(packed);

            int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos target = new BlockPos(x, surfaceY - 1, z);

            if (level.isOutsideBuildHeight(target)) continue;

            BlockState existing = level.getBlockState(target);
            if (!isReplaceableSurface(level, target, existing)) continue;

            level.setBlock(target, gravelState, Block.UPDATE_ALL);
        }
    }

    private static boolean isReplaceableSurface(Level level, BlockPos pos, BlockState state) {
        if (state.isAir() || !state.getFluidState().isEmpty()) return false;
        if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)) return false;
        if (state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK)) return true;
        return state.isSolidRender(level, pos);
    }
}
