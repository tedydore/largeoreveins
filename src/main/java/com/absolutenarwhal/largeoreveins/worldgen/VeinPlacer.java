package com.absolutenarwhal.largeoreveins.worldgen;

import com.absolutenarwhal.largeoreveins.veindata.OreVeinConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class VeinPlacer {

    private static final ResourceLocation AIR = ResourceLocation.parse("minecraft:air");

    // Reused for deterministic per-block ore selection. Placement only ever runs
    // on the server thread, so a single shared instance is safe and avoids
    // allocating a Random for every single block that is placed.
    private static final Random ORE_RANDOM = new Random();

    public static void placeInChunk(OreVeinConfig vein, BlockPos origin, LevelChunk chunk, Random random, long seed) {
        switch (vein.type()) {
            case CLUSTER -> placeCluster(vein, origin, chunk, random, seed);
            case DISK -> placeDisk(vein, origin, chunk, random, seed);
            case PIPE -> placePipe(vein, origin, chunk, random, seed);
        }
    }

    private record MetaBall(double x, double y, double z, double radius) {}

    private static void placeCluster(
            OreVeinConfig vein,
            BlockPos origin,
            LevelChunk chunk,
            Random random,
            long seed
    ) {
        int size = vein.size();
        int count = Math.max(2, size / 2);

        List<MetaBall> balls = new ArrayList<>(count);

        // Overlapping metaballs defining the cluster shape.
        for (int i = 0; i < count; i++) {
            double x = (random.nextDouble() - 0.5) * size;
            double y = (random.nextDouble() - 0.5) * size * 0.6;
            double z = (random.nextDouble() - 0.5) * size;

            double radius = size * (0.15 + random.nextDouble() * 0.15);

            balls.add(new MetaBall(x, y, z, radius));
        }

        int extent = size;
        ChunkPos cp = chunk.getPos();

        // Only iterate the part of the vein volume that can land inside this
        // chunk (and inside the vein's Y range). Everything outside would be
        // discarded by the old bounds checks anyway.
        int dxMin = Math.max(-extent, cp.getMinBlockX() - origin.getX());
        int dxMax = Math.min(extent, cp.getMaxBlockX() - origin.getX());
        int dyMin = Math.max(-extent, vein.minY() - origin.getY());
        int dyMax = Math.min(extent, vein.maxY() - origin.getY());
        int dzMin = Math.max(-extent, cp.getMinBlockZ() - origin.getZ());
        int dzMax = Math.min(extent, cp.getMaxBlockZ() - origin.getZ());

        // shapeNoise is in [0,1], so any field below this can never pass the
        // real threshold test and can be skipped without evaluating noise.
        double minThreshold = 2.2 - vein.noise() * 1.5;

        for (int dx = dxMin; dx <= dxMax; dx++) {
            for (int dy = dyMin; dy <= dyMax; dy++) {
                for (int dz = dzMin; dz <= dzMax; dz++) {
                    double field = 0;
                    for (MetaBall ball : balls) {
                        double x = dx - ball.x();
                        double y = dy - ball.y();
                        double z = dz - ball.z();
                        double distSq = x * x + y * y + z * z;
                        field += ball.radius() * ball.radius() / (distSq + 1.0);
                    }

                    if (field < minThreshold) continue;

                    BlockPos pos = origin.offset(dx, dy, dz);

                    // Cheap test first: if the existing block is not one this
                    // vein replaces, no amount of noise can make it placeable.
                    ResourceLocation existingId = existingReplaceableId(vein, pos, chunk);
                    if (existingId == null) continue;

                    double shapeNoise = VeinNoise.fractal(
                            pos.getX() * 0.10,
                            pos.getY() * 0.10,
                            pos.getZ() * 0.10,
                            seed + 100,
                            2
                    );

                    double threshold = 2.2
                            + (shapeNoise - 0.5) * vein.noise() * 3.0;

                    if (field < threshold) continue;

                    double densityNoise = VeinNoise.fractal(
                            pos.getX() * 0.16,
                            pos.getY() * 0.16,
                            pos.getZ() * 0.16,
                            seed + 200,
                            3
                    );

                    double chance = vein.density() * (0.5 + densityNoise);

                    if (VeinNoise.blockRandom(
                            pos.getX(), pos.getY(), pos.getZ(),
                            seed + 300
                    ) > chance) {
                        continue;
                    }

                    place(
                            vein,
                            pos,
                            chunk,
                            existingId,
                            VeinNoise.hashForBlock(
                                    pos.getX(), pos.getY(), pos.getZ(), seed
                            )
                    );
                }
            }
        }
    }

    private static void placeDisk(
            OreVeinConfig vein,
            BlockPos origin,
            LevelChunk chunk,
            Random angleRandom,
            long seed
    ) {
        int radius = vein.radius();
        int height = vein.height();
        int halfHeight = height / 2;

        // Disk tilt: at most ~35 degrees.
        double maxTilt = Math.toRadians(35.0);
        double pitch = (angleRandom.nextDouble() * 2.0 - 1.0) * maxTilt;
        double yaw = angleRandom.nextDouble() * Math.PI * 2.0;

        // Normal vector of the disk plane.
        double nx = Math.sin(pitch) * Math.cos(yaw);
        double ny = Math.cos(pitch);
        double nz = Math.sin(pitch) * Math.sin(yaw);

        // Orthonormal basis inside the disk plane.
        double ux = Math.cos(yaw);
        double uy = 0.0;
        double uz = -Math.sin(yaw);

        double vx = -Math.sin(pitch) * Math.sin(yaw);
        double vy = Math.cos(pitch);
        double vz = -Math.sin(pitch) * Math.cos(yaw);

        int extent = (int) Math.ceil(radius + halfHeight * Math.sin(maxTilt)) + 1;
        int verticalExtent = (int) Math.ceil(
                radius * Math.sin(maxTilt) + halfHeight
        ) + 1;

        ChunkPos cp = chunk.getPos();

        int dxMin = Math.max(-extent, cp.getMinBlockX() - origin.getX());
        int dxMax = Math.min(extent, cp.getMaxBlockX() - origin.getX());
        int dyMin = Math.max(-verticalExtent, vein.minY() - origin.getY());
        int dyMax = Math.min(verticalExtent, vein.maxY() - origin.getY());
        int dzMin = Math.max(-extent, cp.getMinBlockZ() - origin.getZ());
        int dzMax = Math.min(extent, cp.getMaxBlockZ() - origin.getZ());

        // Upper bounds for the noise-driven radius and thickness, used to reject
        // candidates before any noise is evaluated.
        double maxShapeRadius = radius * (1.0 + 0.5 * vein.noise());
        double maxHalfHeight = halfHeight * 1.2;

        for (int dx = dxMin; dx <= dxMax; dx++) {
            for (int dz = dzMin; dz <= dzMax; dz++) {
                for (int dy = dyMin; dy <= dyMax; dy++) {

                    // Projection of the point onto the disk's local axes.
                    double u = dx * ux + dy * uy + dz * uz;
                    double v = dx * vx + dy * vy + dz * vz;
                    double w = dx * nx + dy * ny + dz * nz;

                    if (Math.abs(w) > maxHalfHeight) continue;

                    double dist = Math.sqrt(u * u + v * v);

                    if (dist > maxShapeRadius) continue;

                    BlockPos pos = origin.offset(dx, dy, dz);

                    ResourceLocation existingId = existingReplaceableId(vein, pos, chunk);
                    if (existingId == null) continue;

                    double noise = VeinNoise.fractal(
                            pos.getX() * 0.08,
                            pos.getY() * 0.12,
                            pos.getZ() * 0.08,
                            seed,
                            3
                    );

                    double shapeRadius = radius
                            * (1.0 + (noise - 0.5) * vein.noise());

                    if (dist > shapeRadius) continue;

                    // Uneven thickness.
                    double thicknessNoise = VeinNoise.noise(
                            pos.getX() * 0.15,
                            pos.getY() * 0.08,
                            pos.getZ() * 0.15,
                            seed + 50
                    );

                    double localHalfHeight =
                            halfHeight * (0.8 + thicknessNoise * 0.4);

                    if (Math.abs(w) > localHalfHeight) continue;

                    double densityNoise = VeinNoise.fractal(
                            pos.getX() * 0.16,
                            pos.getY() * 0.16,
                            pos.getZ() * 0.16,
                            seed + 100,
                            3
                    );

                    double chance = vein.density() * (0.5 + densityNoise);

                    if (VeinNoise.blockRandom(
                            pos.getX(), pos.getY(), pos.getZ(),
                            seed + 200
                    ) > chance) {
                        continue;
                    }

                    place(
                            vein,
                            pos,
                            chunk,
                            existingId,
                            VeinNoise.hashForBlock(
                                    pos.getX(), pos.getY(), pos.getZ(), seed
                            )
                    );
                }
            }
        }
    }

    private static void placePipe(
            OreVeinConfig vein,
            BlockPos origin,
            LevelChunk chunk,
            Random random,
            long seed
    ) {
        int height = Math.max(1, vein.height());
        int radius = vein.radius();

        int skew = vein.minSkew()
                + random.nextInt(
                Math.max(1, vein.maxSkew() - vein.minSkew() + 1)
        );

        int slant = vein.minSlant()
                + random.nextInt(
                Math.max(1, vein.maxSlant() - vein.minSlant() + 1)
        );

        // Horizontal offset direction.
        double angle = random.nextDouble() * Math.PI * 2.0;
        double dirX = Math.cos(angle);
        double dirZ = Math.sin(angle);

        int sign = random.nextBoolean() ? 1 : -1;

        // Maximum tilt of the pipe axis from vertical.
        double maxTiltDegrees = 60.0;
        double tilt = Math.toRadians(
                random.nextDouble() * maxTiltDegrees
        );

        // Horizontal offset per block of vertical height.
        double tiltX = Math.sin(tilt) * dirX;
        double tiltZ = Math.sin(tilt) * dirZ;

        int tiltOffset = (int) Math.ceil(height * Math.sin(tilt));
        int horizontalExtent = radius + skew + tiltOffset + 2;

        ChunkPos cp = chunk.getPos();

        int dyMin = Math.max(-height, vein.minY() - origin.getY());
        int dyMax = Math.min(height, vein.maxY() - origin.getY());

        // Edge noise can grow the radius by at most this much.
        double maxEdge = vein.noise() * 2.0;

        for (int dy = dyMin; dy <= dyMax; dy++) {
            double yScaled = (double) dy / height;

            // Shift the pipe axis depending on height.
            double axisX = dy * tiltX + skew * dirX * yScaled;
            double axisZ = dy * tiltZ + skew * dirZ * yScaled;

            double yFactor = sign * yScaled + 0.5;

            double currentRadius = radius - slant * yFactor;

            // Taper the ends of the pipe.
            int taperStart = height - 3 * radius;

            if (Math.abs(dy) > taperStart) {
                double factor = Math.max(
                        0.0,
                        (double) (height - Math.abs(dy))
                                / Math.max(1, 3 * radius)
                );

                currentRadius *= factor;
            }

            currentRadius = Math.max(0.0, currentRadius);

            double maxRadius = currentRadius + maxEdge;
            if (maxRadius <= 0.0) continue;
            double maxRadiusSq = maxRadius * maxRadius;

            int centerX = (int) Math.round(axisX);
            int centerZ = (int) Math.round(axisZ);

            int dxMin = Math.max(
                    -horizontalExtent,
                    cp.getMinBlockX() - origin.getX() - centerX
            );
            int dxMax = Math.min(
                    horizontalExtent,
                    cp.getMaxBlockX() - origin.getX() - centerX
            );
            int dzMin = Math.max(
                    -horizontalExtent,
                    cp.getMinBlockZ() - origin.getZ() - centerZ
            );
            int dzMax = Math.min(
                    horizontalExtent,
                    cp.getMaxBlockZ() - origin.getZ() - centerZ
            );

            for (int dx = dxMin; dx <= dxMax; dx++) {
                for (int dz = dzMin; dz <= dzMax; dz++) {

                    // Coordinates relative to the current cross-section centre.
                    double localX = dx - (axisX - centerX);
                    double localZ = dz - (axisZ - centerZ);

                    if (localX * localX + localZ * localZ >= maxRadiusSq) {
                        continue;
                    }

                    BlockPos pos = origin.offset(centerX + dx, dy, centerZ + dz);

                    ResourceLocation existingId = existingReplaceableId(vein, pos, chunk);
                    if (existingId == null) continue;

                    double edgeNoise = (
                            VeinNoise.fractal(
                                    pos.getX() * 0.25,
                                    pos.getY() * 0.05,
                                    pos.getZ() * 0.25,
                                    seed + 100,
                                    2
                            ) - 0.5
                    ) * vein.noise() * 4.0;

                    double trueRadius = currentRadius + edgeNoise;

                    if (trueRadius <= 0.0
                            || localX * localX + localZ * localZ
                            >= trueRadius * trueRadius) {
                        continue;
                    }

                    double densityNoise = VeinNoise.fractal(
                            pos.getX() * 0.14,
                            pos.getY() * 0.14,
                            pos.getZ() * 0.14,
                            seed + 200,
                            3
                    );

                    double chance = vein.density() * (0.5 + densityNoise);

                    if (VeinNoise.blockRandom(
                            pos.getX(),
                            pos.getY(),
                            pos.getZ(),
                            seed + 300
                    ) > chance) {
                        continue;
                    }

                    place(
                            vein,
                            pos,
                            chunk,
                            existingId,
                            VeinNoise.hashForBlock(
                                    pos.getX(), pos.getY(), pos.getZ(), seed
                            )
                    );
                }
            }
        }
    }

    /**
     * Returns the id of the block already present at {@code pos} if the vein is
     * able to replace it, or {@code null} otherwise. The position is assumed to
     * already be inside the chunk and inside the vein's Y range.
     */
    private static ResourceLocation existingReplaceableId(
            OreVeinConfig vein,
            BlockPos pos,
            LevelChunk chunk
    ) {
        int sectionIndex = chunk.getSectionIndex(pos.getY());
        if (sectionIndex < 0 || sectionIndex >= chunk.getSectionsCount()) return null;

        LevelChunkSection section = chunk.getSection(sectionIndex);

        int localX = pos.getX() & 15;
        int localY = pos.getY() & 15;
        int localZ = pos.getZ() & 15;

        BlockState existing = section.getBlockState(localX, localY, localZ);
        ResourceLocation existingId = BuiltInRegistries.BLOCK.getKey(existing.getBlock());

        return vein.replaceBlocks().containsKey(existingId) ? existingId : null;
    }

    private static void place(
            OreVeinConfig vein,
            BlockPos pos,
            LevelChunk chunk,
            ResourceLocation existingId,
            long blockSeed
    ) {
        ResourceLocation blockToPlace = vein.replaceBlocks().get(existingId);

        ORE_RANDOM.setSeed(blockSeed);

        // If separate ore weights are configured per host rock.
        if (!vein.oreWeights().isEmpty()) {
            Map<ResourceLocation, Integer> weights =
                    vein.oreWeights().get(existingId);

            // No suitable ores for this host rock.
            if (weights == null || weights.isEmpty()) return;

            ResourceLocation selected = selectOre(weights, ORE_RANDOM);

            if (selected == null) return;

            blockToPlace = selected;
        }

        boolean useRare = vein.rareBlock() != null
                && !vein.rareBlock().equals(AIR)
                && vein.rareBlockChance() > 0
                && ORE_RANDOM.nextDouble() < vein.rareBlockChance();

        if (useRare) {
            blockToPlace = vein.rareBlock();
        }

        Block block = BuiltInRegistries.BLOCK.get(blockToPlace);

        if (block == null) return;

        int sectionIndex = chunk.getSectionIndex(pos.getY());
        if (sectionIndex < 0 || sectionIndex >= chunk.getSectionsCount()) return;

        LevelChunkSection section = chunk.getSection(sectionIndex);

        section.setBlockState(
                pos.getX() & 15,
                pos.getY() & 15,
                pos.getZ() & 15,
                block.defaultBlockState(),
                false
        );
    }

    private static ResourceLocation selectOre(
            Map<ResourceLocation, Integer> ores,
            Random random
    ) {
        int totalWeight = ores.values().stream()
                .mapToInt(Integer::intValue)
                .sum();

        if (totalWeight <= 0) return null;

        int roll = random.nextInt(totalWeight);

        for (Map.Entry<ResourceLocation, Integer> entry
                : ores.entrySet()) {

            roll -= entry.getValue();

            if (roll < 0) {
                return entry.getKey();
            }
        }

        return null;
    }
}
