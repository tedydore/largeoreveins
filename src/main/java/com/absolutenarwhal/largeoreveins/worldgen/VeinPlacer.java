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
    public static void placeInChunk(OreVeinConfig vein, BlockPos origin, LevelChunk chunk, Random random, long seed) {
        switch (vein.type()) {
            case VEIN  -> placeVein(vein, origin, chunk, random);
            case BLOB  -> placeBlob(vein, origin, chunk, random, vein.size());
            case PLATE -> placePlate(vein, origin, chunk, random);

            case CLUSTER -> placeCluster(vein, origin, chunk, seed);
            case DISK -> placeDisk(vein, origin, chunk, seed);
            case PIPE -> placePipe(vein, origin, chunk, seed);
        }
    }

    private static void placeVein(OreVeinConfig vein, BlockPos origin, LevelChunk chunk, Random random) {
        int branches = vein.size() / 2;
        int blobSize = vein.size() / 3;

        BlockPos current = origin;
        for (int b = 0; b < branches; b++) {
            placeBlob(vein, current, chunk, random, blobSize);
            current = current.offset(
                random.nextInt(blobSize) - blobSize / 2,
                random.nextInt(3) - 1,
                random.nextInt(blobSize) - blobSize / 2
            );
        }
    }

    private static void placeBlob(OreVeinConfig vein, BlockPos origin, LevelChunk chunk, Random random, int size) {
        float radius = size / 2.0f;
        for (int dx = -(int) radius; dx <= (int) radius; dx++) {
            for (int dy = -(int) radius; dy <= (int) radius; dy++) {
                for (int dz = -(int) radius; dz <= (int) radius; dz++) {
                    float dist = (dx * dx) / (radius * radius)
                        + (dy * dy) / (radius * 0.75f * radius * 0.75f)
                        + (dz * dz) / (radius * radius);
                    if (dist > 1.0f) continue;
                    float chance = 1.0f - (dist * 0.8f);
                    if (random.nextFloat() > chance) continue;
                    tryPlace(vein, origin.offset(dx, dy, dz), chunk, random);
                }
            }
        }
    }

    private static void placePlate(OreVeinConfig vein, BlockPos origin, LevelChunk chunk, Random random) {
        float radius = vein.size() / 2.0f;
        int thickness = 1 + random.nextInt(3);
        for (int dx = -(int) radius; dx <= (int) radius; dx++) {
            for (int dz = -(int) radius; dz <= (int) radius; dz++) {
                float dist = (dx * dx + dz * dz) / (radius * radius);
                if (dist > 1.0f) continue;
                if (random.nextFloat() > 1.0f - (dist * 0.6f)) continue;
                for (int dy = 0; dy < thickness; dy++) {
                    if (dy > 0 && random.nextFloat() > 0.7f) continue;
                    tryPlace(vein, origin.offset(dx, dy, dz), chunk, random);
                }
            }
        }
    }

    private record MetaBall(
            double x, double y, double z,
            double radius
    ) {}

    private static void placeCluster(
            OreVeinConfig vein,
            BlockPos origin,
            LevelChunk chunk,
            long seed
    ) {
        Random random = new Random(seed);

        int size = vein.size();
        int count = Math.max(5, size / 2);

        List<MetaBall> balls = new ArrayList<>();

        // Creating overlaping metaballs
        for (int i = 0; i < count; i++) {
            double x = (random.nextDouble() - 0.5) * size;
            double y = (random.nextDouble() - 0.5) * size * 0.6;
            double z = (random.nextDouble() - 0.5) * size;

            double radius = size * (
                    0.15 + random.nextDouble() * 0.15
            );

            balls.add(new MetaBall(x, y, z, radius));
        }

        int extent = size;

        for (int dx = -extent; dx <= extent; dx++) {
            for (int dy = -extent; dy <= extent; dy++) {
                for (int dz = -extent; dz <= extent; dz++) {

                    double field = 0;

                    for (MetaBall ball : balls) {
                        double x = dx - ball.x();
                        double y = dy - ball.y();
                        double z = dz - ball.z();

                        double distSq =
                                x * x + y * y + z * z;

                        field += ball.radius() * ball.radius()
                                / (distSq + 1.0);
                    }

                    BlockPos pos = origin.offset(dx, dy, dz);

                    // Edge noise
                    double shapeNoise = VeinNoise.fractal(
                            pos.getX() * 0.10,
                            pos.getY() * 0.10,
                            pos.getZ() * 0.10,
                            seed + 100,
                            2
                    );

                    double threshold = 2.2
                            + (shapeNoise - 0.5) * vein.noise() * 3.0;

                    if (field < threshold) {
                        continue;
                    }

                    // Central noise
                    double densityNoise = VeinNoise.fractal(
                            pos.getX() * 0.16,
                            pos.getY() * 0.16,
                            pos.getZ() * 0.16,
                            seed + 200,
                            3
                    );

                    double chance = vein.density()
                            * (0.5 + densityNoise);

                    if (VeinNoise.blockRandom(
                            pos.getX(), pos.getY(), pos.getZ(),
                            seed + 300
                    ) > chance) {
                        continue;
                    }

                    tryPlace(vein, pos, chunk, new Random(
                            VeinNoise.hashForBlock(
                                    pos.getX(), pos.getY(), pos.getZ(), seed
                            )
                    ));
                }
            }
        }
    }

    private static void placeDisk(
            OreVeinConfig vein,
            BlockPos origin,
            LevelChunk chunk,
            long seed
    ) {
        int radius = vein.radius();
        int height = vein.height();

        int halfHeight = height / 2;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {

                for (int dy = -halfHeight; dy <= halfHeight; dy++) {

                    BlockPos pos = origin.offset(dx, dy, dz);

                    double noise = VeinNoise.fractal(
                            pos.getX() * 0.08,
                            pos.getY() * 0.12,
                            pos.getZ() * 0.08,
                            seed,
                            3
                    );

                    double shapeRadius = radius
                            * (1.0 + (noise - 0.5) * vein.noise());

                    double dist = Math.sqrt(dx * dx + dz * dz);

                    if (dist > shapeRadius) {
                        continue;
                    }

                    // Uneven thickness of disk
                    double thicknessNoise = VeinNoise.noise(
                            pos.getX() * 0.15,
                            pos.getY() * 0.08,
                            pos.getZ() * 0.15,
                            seed + 50
                    );

                    double localHalfHeight =
                            halfHeight * (0.8 + thicknessNoise * 0.4);

                    if (Math.abs(dy) > localHalfHeight) {
                        continue;
                    }

                    double densityNoise = VeinNoise.fractal(
                            pos.getX() * 0.16,
                            pos.getY() * 0.16,
                            pos.getZ() * 0.16,
                            seed + 100,
                            3
                    );

                    double chance = vein.density()
                            * (0.5 + densityNoise);

                    if (VeinNoise.blockRandom(
                            pos.getX(), pos.getY(), pos.getZ(),
                            seed + 200
                    ) > chance) {
                        continue;
                    }

                    tryPlace(
                            vein, pos, chunk,
                            new Random(VeinNoise.hashForBlock(
                                    pos.getX(), pos.getY(), pos.getZ(), seed
                            ))
                    );
                }
            }
        }
    }

    private static void placePipe(
            OreVeinConfig vein,
            BlockPos origin,
            LevelChunk chunk,
            long seed
    ) {
        Random random = new Random(seed);

        int height = vein.height();
        int radius = vein.radius();

        int skew = vein.minSkew()
                + random.nextInt(
                Math.max(1, vein.maxSkew() - vein.minSkew() + 1)
        );

        int slant = vein.minSlant()
                + random.nextInt(
                Math.max(1, vein.maxSlant() - vein.minSlant() + 1)
        );

        double angle = random.nextDouble() * Math.PI * 2;

        double dirX = Math.cos(angle);
        double dirZ = Math.sin(angle);

        int sign = random.nextBoolean() ? 1 : -1;

        for (int dy = -height; dy <= height; dy++) {

            double yScaled = (double) dy / height;

            int centerX = (int) Math.round(
                    skew * dirX * yScaled
            );

            int centerZ = (int) Math.round(
                    skew * dirZ * yScaled
            );

            double yFactor = sign * yScaled + 0.5;

            double currentRadius =
                    radius - slant * yFactor;

            // Сужение концов.
            int taperStart = height - 3 * radius;

            if (Math.abs(dy) > taperStart) {
                double factor = Math.max(
                        0,
                        (double) (height - Math.abs(dy))
                                / Math.max(1, 3 * radius)
                );

                currentRadius *= factor;
            }

            for (int dx = -radius - skew - 2;
                 dx <= radius + skew + 2;
                 dx++) {

                for (int dz = -radius - skew - 2;
                     dz <= radius + skew + 2;
                     dz++) {

                    BlockPos pos = origin.offset(
                            centerX + dx,
                            dy,
                            centerZ + dz
                    );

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

                    if (dx * dx + dz * dz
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

                    double chance = vein.density()
                            * (0.5 + densityNoise);

                    if (VeinNoise.blockRandom(
                            pos.getX(), pos.getY(), pos.getZ(),
                            seed + 300
                    ) > chance) {
                        continue;
                    }

                    tryPlace(
                            vein, pos, chunk,
                            new Random(VeinNoise.hashForBlock(
                                    pos.getX(), pos.getY(), pos.getZ(), seed
                            ))
                    );
                }
            }
        }
    }

    private static void tryPlace(OreVeinConfig vein, BlockPos pos, LevelChunk chunk, Random random) {
        if (pos.getY() < vein.minY() || pos.getY() > vein.maxY()) return;

        ChunkPos chunkPos = chunk.getPos();
        if (pos.getX() < chunkPos.getMinBlockX() || pos.getX() > chunkPos.getMaxBlockX()) return;
        if (pos.getZ() < chunkPos.getMinBlockZ() || pos.getZ() > chunkPos.getMaxBlockZ()) return;

        // get the chunk section for this Y position
        int sectionIndex = chunk.getSectionIndex(pos.getY());
        if (sectionIndex < 0 || sectionIndex >= chunk.getSectionsCount()) return;
        LevelChunkSection section = chunk.getSection(sectionIndex);

        int localX = pos.getX() & 15;
        int localY = pos.getY() & 15;
        int localZ = pos.getZ() & 15;

        BlockState existing = section.getBlockState(localX, localY, localZ);
        ResourceLocation existingId = BuiltInRegistries.BLOCK.getKey(existing.getBlock());

//        ResourceLocation replacement = vein.replaceBlocks().get(existingId);
//        if (replacement == null) return;
        ResourceLocation replacement = vein.replaceBlocks().get(existingId);
        if (replacement == null) return;

        if (!vein.oreWeights().isEmpty()) {
            replacement = selectOre(vein.oreWeights(), random);

            if (replacement == null) return;
        }

        boolean useRare = vein.rareBlock() != null
            && !vein.rareBlock().equals(ResourceLocation.parse("minecraft:air"))
            && vein.rareBlockChance() > 0
            && random.nextDouble() < vein.rareBlockChance();

        ResourceLocation blockToPlace = useRare ? vein.rareBlock() : replacement;
        Block block = BuiltInRegistries.BLOCK.get(blockToPlace);
        if (block == null) return;

        // write directly to section storage to bypass update hooks and not cause insane TPS lag with sable
        section.setBlockState(localX, localY, localZ, block.defaultBlockState(), false);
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
