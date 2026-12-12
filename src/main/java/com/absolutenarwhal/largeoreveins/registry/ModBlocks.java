package com.absolutenarwhal.largeoreveins.registry;

import com.absolutenarwhal.largeoreveins.LargeOreVeins;
import com.absolutenarwhal.largeoreveins.registry.items.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.world.item.Item;

import java.util.function.Supplier;


public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, LargeOreVeins.MOD_ID);

    public static final DeferredHolder<Block, Block> GRAVEL_LEAD_ORE = registerGravel("gravel_lead_ore");
    public static final DeferredHolder<Block, Block> GRAVEL_IRON_ORE = registerGravel("gravel_iron_ore");
    public static final DeferredHolder<Block, Block> GRAVEL_COPPER_ORE = registerGravel("gravel_copper_ore");
    public static final DeferredHolder<Block, Block> GRAVEL_ZINC_ORE = registerGravel("gravel_zinc_ore");
    public static final DeferredHolder<Block, Block> GRAVEL_TIN_ORE = registerGravel("gravel_tin_ore");
    public static final DeferredHolder<Block, Block> GRAVEL_GOLD_ORE = registerGravel("gravel_gold_ore");
    public static final DeferredHolder<Block, Block> GRAVEL_PLATINUM_ORE = registerGravel("gravel_platinum_ore");
    public static final DeferredHolder<Block, Block> GRAVEL_COAL_ORE = registerGravel("gravel_coal_ore");
    public static final DeferredHolder<Block, Block> GRAVEL_DIAMOND_ORE = registerGravel("gravel_diamond_ore");
    public static final DeferredHolder<Block, Block> GRAVEL_EMERALD_ORE = registerGravel("gravel_emerald_ore");
    public static final DeferredHolder<Block, Block> GRAVEL_REDSTONE_ORE = registerGravel("gravel_redstone_ore");
    public static final DeferredHolder<Block, Block> GRAVEL_LAPIS_ORE = registerGravel("gravel_lapis_ore");

    private static DeferredHolder<Block, Block> registerGravel(String name) {
        return registerBlock(name, () -> new OreGravelBlock(Block.Properties.of()
                .sound(SoundType.GRAVEL)
                .mapColor(MapColor.STONE)
                .instrument(NoteBlockInstrument.SNARE)
                .strength(0.6F)));
    }

    private static <T extends Block> DeferredHolder<Block, T> registerBlock(String name, Supplier<T> block) {
        var toReturn = BLOCKS.register(name, block);
        ModItems.ITEMS.register(name, () -> new BlockItem(toReturn.get(), new Item.Properties()));
        return toReturn;
    }

    private static <T extends Block> DeferredHolder<Block, T> registerBlockWithoutItem(String name, Supplier<T> block) {
        return BLOCKS.register(name, block);
    }

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
    }
}
