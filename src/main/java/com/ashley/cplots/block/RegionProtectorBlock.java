package com.ashley.cplots.block;

import com.ashley.cplots.api.util.helper.ClientUtils;
import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import com.ashley.cplots.client.ClientBlockEventHandlers;
import com.ashley.cplots.registry.BlockEntityRegistry;
import com.ashley.cplots.screen.RegionProtectorOptionsScreen;
import com.ashley.cplots.api.Location;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public class RegionProtectorBlock extends BaseEntityBlock {
    @Override
    protected com.mojang.serialization.MapCodec<? extends BaseEntityBlock> codec() { return com.mojang.serialization.MapCodec.unit(RegionProtectorBlock::new); }
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) { return handleUse(state, level, pos, player, InteractionHand.MAIN_HAND, hit); }
    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return net.minecraft.world.ItemInteractionResult.valueOf(handleUse(state, level, pos, player, hand, hit).name());
    }

    public RegionProtectorBlock() {
        super(Properties.of().mapColor(MapColor.STONE).sound(SoundType.WOOD).strength(-1.0F, 3600000.0F));
    }

    public InteractionResult handleUse(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {

        if (player.isSpectator()) return InteractionResult.FAIL;

        Location location = new Location(level, pos);

        if (location.getBlockEntity() instanceof RegionProtectorBlockEntity protector) {

            if (com.ashley.cplots.packet.PacketAccess.isAdministrator(player)) {

                if (level.isClientSide()) {
                    ClientUtils.runClient(() -> ClientBlockEventHandlers.openRegionProtectorGui(player, hand, protector));
                }


                return InteractionResult.SUCCESS;
            }
        }

        return InteractionResult.FAIL;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {

        if (!state.is(newState.getBlock())) {
            com.ashley.cplots.persistence.PersistentPlots.removeProtector(level,pos);
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return BlockEntityRegistry.REGION_PROTECTOR.get().create(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        return createTickerHelper(blockEntityType, BlockEntityRegistry.REGION_PROTECTOR.get(), RegionProtectorBlockEntity::tick);
    }

    @Override
    public RenderShape getRenderShape(BlockState pState) {
        return RenderShape.MODEL;
    }
}
