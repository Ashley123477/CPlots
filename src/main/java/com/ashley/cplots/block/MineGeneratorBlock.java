package com.ashley.cplots.block;

import com.ashley.cplots.api.util.helper.ClientUtils;
import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.client.ClientBlockEventHandlers;
import com.ashley.cplots.registry.BlockEntityRegistry;
import com.ashley.cplots.screen.MineGeneratorScreenOptions;
import com.ashley.cplots.api.Location;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;


public class MineGeneratorBlock extends BaseEntityBlock {
    @Override
    protected com.mojang.serialization.MapCodec<? extends BaseEntityBlock> codec() { return com.mojang.serialization.MapCodec.unit(MineGeneratorBlock::new); }
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) { return handleUse(state, level, pos, player, InteractionHand.MAIN_HAND, hit); }
    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return net.minecraft.world.ItemInteractionResult.valueOf(handleUse(state, level, pos, player, hand, hit).name());
    }

    public MineGeneratorBlock() {
        super(Properties.of().mapColor(MapColor.STONE)
                .sound(SoundType.WOOD)
                .strength(-1.0F, 3600000.0F)
                .noLootTable()); // Updated to `noLootTable` in 1.20.1
    }

    public InteractionResult handleUse(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {

        if (player.isSpectator()) return InteractionResult.FAIL;

        Location location = new Location(level, pos);

        if (location.getBlockEntity() instanceof MineGeneratorBlockEntity mineGenerator) {

            if (com.ashley.cplots.packet.PacketAccess.isAdministrator(player)) {

                if (player.isCrouching()) {
                    if (!level.isClientSide()) {
                        ((ServerPlayer) player).openMenu(mineGenerator, pos); // Updated method for opening a GUI
                    }
                } else if (level.isClientSide()) {
                    ClientUtils.runClient(() -> ClientBlockEventHandlers.openMineGeneratorGui(player, hand, mineGenerator));
                }

            }

            return InteractionResult.SUCCESS;
        }

        return InteractionResult.FAIL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return BlockEntityRegistry.MINE_GENERATOR.get().create(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        return level.isClientSide ? null : createTickerHelper(blockEntityType, BlockEntityRegistry.MINE_GENERATOR.get(), MineGeneratorBlockEntity::tick);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
