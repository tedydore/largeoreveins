package com.absolutenarwhal.largeoreveins.worldgen;

public final class VeinNoise {

    private VeinNoise() {}

    private static double fade(double t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static long hash(int x, int y, int z, long seed) {
        long h = seed;
        h ^= (long) x * 0x9E3779B97F4A7C15L;
        h ^= (long) y * 0xC2B2AE3D27D4EB4FL;
        h ^= (long) z * 0x165667B19E3779F9L;

        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;

        return h ^ (h >>> 31);
    }

    public static long hashForBlock(
            int x, int y, int z, long seed
    ) {
        return hash(x, y, z, seed);
    }

    private static double randomValue(
            int x, int y, int z, long seed
    ) {
        long h = hash(x, y, z, seed);
        return (h >>> 11) * 0x1.0p-53;
    }

    public static double noise(
            double x, double y, double z, long seed
    ) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        int iz = (int) Math.floor(z);

        double fx = fade(x - ix);
        double fy = fade(y - iy);
        double fz = fade(z - iz);

        double c000 = randomValue(ix, iy, iz, seed);
        double c100 = randomValue(ix + 1, iy, iz, seed);
        double c010 = randomValue(ix, iy + 1, iz, seed);
        double c110 = randomValue(ix + 1, iy + 1, iz, seed);

        double c001 = randomValue(ix, iy, iz + 1, seed);
        double c101 = randomValue(ix + 1, iy, iz + 1, seed);
        double c011 = randomValue(ix, iy + 1, iz + 1, seed);
        double c111 = randomValue(ix + 1, iy + 1, iz + 1, seed);

        double x00 = lerp(c000, c100, fx);
        double x10 = lerp(c010, c110, fx);
        double x01 = lerp(c001, c101, fx);
        double x11 = lerp(c011, c111, fx);

        double y0 = lerp(x00, x10, fy);
        double y1 = lerp(x01, x11, fy);

        return lerp(y0, y1, fz);
    }

    public static double fractal(
            double x, double y, double z,
            long seed, int octaves
    ) {
        double value = 0;
        double amplitude = 1;
        double totalAmplitude = 0;
        double frequency = 1;

        for (int i = 0; i < octaves; i++) {
            value += noise(
                    x * frequency,
                    y * frequency,
                    z * frequency,
                    seed + i * 7919L
            ) * amplitude;

            totalAmplitude += amplitude;
            amplitude *= 0.5;
            frequency *= 2.0;
        }

        return value / totalAmplitude;
    }

    public static double blockRandom(
            int x, int y, int z, long seed
    ) {
        return randomValue(x, y, z, seed);
    }
}