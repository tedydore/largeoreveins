package com.absolutenarwhal.largeoreveins.veindata;

import com.absolutenarwhal.largeoreveins.LargeOreVeins;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;

import java.util.*;

public class OreVeinConfigLoader extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FOLDER = "ore_veins";

    private static final Map<ResourceLocation, OreVeinConfig> VEINS = new HashMap<>();

    public OreVeinConfigLoader() {
        super(GSON, FOLDER);
    }

    public static Map<ResourceLocation, OreVeinConfig> getAllVeins() {
        return Collections.unmodifiableMap(VEINS);
    }

    public static Optional<OreVeinConfig> getVein(ResourceLocation id) {
        return Optional.ofNullable(VEINS.get(id));
    }

    public static List<OreVeinConfig> getVeinsForDimension(ResourceLocation dimension) {
        return VEINS.values().stream()
            .filter(v -> v.enabled() && v.dimension().equals(dimension))
            .toList();
    }

    @Override
    protected void apply(
        Map<ResourceLocation, JsonElement> resourceLocationJsonElementMap,
        ResourceManager resourceManager,
        ProfilerFiller profilerFiller
    ) {
        VEINS.clear();

        for (Map.Entry<ResourceLocation, JsonElement> entry : resourceLocationJsonElementMap.entrySet()) {
            ResourceLocation fileId = entry.getKey();
            try {
                OreVeinConfig config = parse(fileId, entry.getValue().getAsJsonObject());
                // allows datapack to override mod vein by using the same id
                VEINS.put(config.id(), config);
                LargeOreVeins.LOGGER.debug("Loaded large ore vein: {}", config.id());
            } catch (Exception e) {
                LargeOreVeins.LOGGER.error("Failed to load large ore vein from {}: {}", fileId, e.getMessage());
            }
        }

        LargeOreVeins.LOGGER.info("Loaded {} large ore vein configs", VEINS.size());
    }

    private static OreVeinConfig parse(ResourceLocation fileId, JsonObject json) {
        // id
        ResourceLocation id = ResourceLocation.parse(
            json.get("id").getAsString()
        );

        // dimension
        ResourceLocation dimension = ResourceLocation.parse(
            json.get("dimension").getAsString()
        );

        // ore blocks to use
        Map<ResourceLocation, ResourceLocation> replaceBlocks = new LinkedHashMap<>();
        JsonObject rb = json.getAsJsonObject("replace_blocks");
        for (Map.Entry<String, JsonElement> e : rb.entrySet()) {
            replaceBlocks.put(
                ResourceLocation.parse(e.getKey()),
                ResourceLocation.parse(e.getValue().getAsString())
            );
        }

        // rare block
        ResourceLocation rareBlock = json.has("rare_block")
                ? ResourceLocation.parse(json.get("rare_block").getAsString())
                : ResourceLocation.parse("minecraft:air");

        double rareBlockChance = json.has("rare_block_chance")
                ? json.get("rare_block_chance").getAsFloat()
                : 0.05;

        // vein sizes
        int maxY = json.has("maxY")
                ? json.get("maxY").getAsInt()
                : 60;

        int minY = json.has("minY")
                ? json.get("minY").getAsInt()
                : 0;

        int size = json.has("size")
                ? json.get("size").getAsInt()
                : 25;

        // vein types
        VeinType type = json.has("type")
            ? VeinType.valueOf(json.get("type").getAsString().toUpperCase())
            : VeinType.BLOB;

        // weight
        int defaultWeight = json.has("default_weight")
            ? json.get("default_weight").getAsInt()
            : 1;

        // biome weights
        Map<String, Integer> biomeWeights = new LinkedHashMap<>();
        if (json.has("biome_weights")) {
            JsonObject bw = json.getAsJsonObject("biome_weights");
            for (Map.Entry<String, JsonElement> e : bw.entrySet()) {
                biomeWeights.put(e.getKey(), e.getValue().getAsInt());
            }
        }

        // enabled
        boolean enabled = !json.has("enabled") || json.get("enabled").getAsBoolean();

        int radius = json.has("radius")
                ? json.get("radius").getAsInt()
                : Math.max(1, size / 2);

        int height = json.has("height")
                ? json.get("height").getAsInt()
                : Math.max(1, size);

        double density = json.has("density")
                ? json.get("density").getAsDouble()
                : 0.8;

        double noise = json.has("noise")
                ? json.get("noise").getAsDouble()
                : 0.2;

        int minSkew = json.has("minSkew")
                ? json.get("minSkew").getAsInt()
                : 0;

        int maxSkew = json.has("maxSkew")
                ? json.get("maxSkew").getAsInt()
                : 0;

        int minSlant = json.has("minSlant")
                ? json.get("minSlant").getAsInt()
                : 0;

        int maxSlant = json.has("maxSlant")
                ? json.get("maxSlant").getAsInt()
                : 0;

        // Validate configuration values.
        if (size < 1) {
            throw new IllegalArgumentException("size must be >= 1");
        }
        if (radius < 1) {
            throw new IllegalArgumentException("radius must be >= 1");
        }
        if (height < 1) {
            throw new IllegalArgumentException("height must be >= 1");
        }
        if (!Double.isFinite(density) || density < 0.0 || density > 1.0) {
            throw new IllegalArgumentException("density must be between 0 and 1");
        }
        if (!Double.isFinite(noise) || noise < 0.0 || noise > 1.0) {
            throw new IllegalArgumentException("noise must be between 0 and 1");
        }
        if (minY > maxY) {
            throw new IllegalArgumentException("minY must be <= maxY");
        }

        if (minSkew < 0 || maxSkew < minSkew
                || minSlant < 0 || maxSlant < minSlant) {
            throw new IllegalArgumentException(
                    "Invalid skew/slant range"
            );
        }

        Map<ResourceLocation, Map<ResourceLocation, Integer>> oreWeights =
                new LinkedHashMap<>();

        if (json.has("ore_weights")) {
            JsonObject ores = json.getAsJsonObject("ore_weights");

            for (Map.Entry<String, JsonElement> e : ores.entrySet()) {
                ResourceLocation oreType = ResourceLocation.parse(e.getKey());
                JsonObject oreEntries = e.getValue().getAsJsonObject();

                Map<ResourceLocation, Integer> weights = new LinkedHashMap<>();

                for (Map.Entry<String, JsonElement> entry : oreEntries.entrySet()) {
                    int weight = entry.getValue().getAsInt();

                    if (weight > 0) {
                        weights.put(
                                ResourceLocation.parse(entry.getKey()),
                                weight
                        );
                    }
                }

                if (!weights.isEmpty()) {
                    oreWeights.put(oreType, weights);
                }
            }
        }

        // gravel_type is optional. A missing or invalid value must not prevent
        // the whole vein config from loading.
        ResourceLocation gravelType = null;
        if (json.has("gravel_type") && !json.get("gravel_type").isJsonNull()) {
            String rawGravelType = json.get("gravel_type").getAsString();

            if (!rawGravelType.isBlank()) {
                gravelType = ResourceLocation.tryParse(rawGravelType);

                if (gravelType == null) {
                    LargeOreVeins.LOGGER.warn(
                            "Invalid gravel_type '{}' in vein {}",
                            rawGravelType,
                            id
                    );
                } else if (!BuiltInRegistries.BLOCK.containsKey(gravelType)) {
                    LargeOreVeins.LOGGER.warn(
                            "Unknown gravel block '{}' in vein {}",
                            gravelType,
                            id
                    );
                    gravelType = null;
                }
            }
        }

        return new OreVeinConfig(
            id, dimension, replaceBlocks,
            rareBlock, rareBlockChance,
            maxY, minY, size, type,
            defaultWeight, biomeWeights, enabled,
            radius, height, density, noise, oreWeights,
            minSkew, maxSkew, minSlant, maxSlant,
            gravelType
        );
    }
}
