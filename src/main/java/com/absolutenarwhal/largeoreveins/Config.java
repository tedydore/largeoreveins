package com.absolutenarwhal.largeoreveins;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue CHUNKS_PER_VEIN = BUILDER
            .comment("(redundant) How many chunks per large ore vein, e.g. if this is 5, then each chunk has a 1/5 chance of containing a vein.")
            .defineInRange("chunksPerVein", 3, 1, Integer.MAX_VALUE);

    public static final ModConfigSpec.IntValue CHUNKS_PER_TICK = BUILDER
            .comment("How many chunks to process per server tick. Higher = faster generation but more TPS impact.")
            .defineInRange("chunksPerTick", 10, 1, 100);

    public static final ModConfigSpec.DoubleValue VEIN_SPAWN_CHANCE = BUILDER
            .comment("Ore vein global spawn chance.")
            .defineInRange("veinSpawnChance", 0.05, 0.01, 1.0);

    static final ModConfigSpec SPEC = BUILDER.build();
}
