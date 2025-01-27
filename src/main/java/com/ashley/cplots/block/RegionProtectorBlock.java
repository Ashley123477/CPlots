package com.ashley.cplots.block;

import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import com.ashley.cplots.registry.BlockEntityRegistry;
import com.ashley.cplots.screen.RegionProtectorOptionsScreen;
import com.calemi.ccore.api.general.Location;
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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

public class RegionProtectorBlock extends BaseEntityBlock {

    public RegionProtectorBlock() {
        super(Properties.of().mapColor(MapColor.STONE).sound(SoundType.WOOD).strength(-1.0F, 3600000.0F));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {

        Location location = new Location(level, pos);

        if (location.getBlockEntity() instanceof RegionProtectorBlockEntity protector) {

            if (player.isCreative()) {

                if (level.isClientSide()) {
                    openGui(player, hand, protector);
                }

                return InteractionResult.SUCCESS;
            }
        }

        return InteractionResult.FAIL;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {

        if (!state.is(newState.getBlock())) {
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }

    @OnlyIn(Dist.CLIENT)
    private void openGui (Player player, InteractionHand hand, RegionProtectorBlockEntity protector) {
        Minecraft.getInstance().setScreen(new RegionProtectorOptionsScreen(player, hand, protector));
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