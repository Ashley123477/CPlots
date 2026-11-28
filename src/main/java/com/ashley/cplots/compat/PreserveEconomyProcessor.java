package com.ashley.cplots.compat;

import com.ashley.ceconomy.block.BankBlock;
import com.ashley.ceconomy.block.TradingPostBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import java.util.List;

/** Ephemeral placement processor: reject both existing and template economy blocks before vanilla clearing. */
public final class PreserveEconomyProcessor extends BlockIgnoreProcessor {
    public PreserveEconomyProcessor() { super(List.of()); }
    public static boolean preserved(BlockState state) {
        return state.getBlock() instanceof BankBlock || state.getBlock() instanceof com.ashley.ceconomy.block.EnderBankBlock
                || state.getBlock() instanceof TradingPostBlock;
    }
    @Override public StructureTemplate.StructureBlockInfo process(LevelReader level, BlockPos origin, BlockPos pivot,
            StructureTemplate.StructureBlockInfo original, StructureTemplate.StructureBlockInfo placed,
            StructurePlaceSettings settings, StructureTemplate template) {
        return preserved(placed.state()) || preserved(level.getBlockState(placed.pos())) ? null : placed;
    }
}
