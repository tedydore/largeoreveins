package com.absolutenarwhal.largeoreveins.veindata;

import net.minecraft.resources.ResourceLocation;
import java.util.Map;

public record OreVeinConfig(
        ResourceLocation id,
        ResourceLocation dimension,
        Map<ResourceLocation, ResourceLocation> replaceBlocks,
        ResourceLocation rareBlock,
        double rareBlockChance,
        int maxY,
        int minY,
        int size,
        VeinType type,
        int defaultWeight,
        Map<String, Integer> biomeWeights,
        boolean enabled,

        int radius,
        int height,
        double density,
        double noise,

        // Map<ResourceLocation, Integer> oreWeights,
        Map<ResourceLocation, Map<ResourceLocation, Integer>> oreWeights,
        int minSkew,
        int maxSkew,
        int minSlant,
        int maxSlant,

        ResourceLocation gravelType
) {}
