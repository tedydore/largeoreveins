package com.absolutenarwhal.largeoreveins.registry;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

public class OreGravelBlock extends FallingBlock {
    public static final MapCodec<OreGravelBlock> CODEC = simpleCodec(OreGravelBlock::new);

    public OreGravelBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends FallingBlock> codec() {
        return CODEC;
    }
}
