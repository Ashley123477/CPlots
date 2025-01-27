package com.ashley.cplots.block;

import com.ashley.ceconomynextgen.api.currency.CurrencyHelper;
import com.ashley.cplots.api.util.BlockEntityContainerBase;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.main.CPlots;
import com.ashley.cplots.registry.BlockEntityRegistry;
import com.ashley.cplots.screen.RentAcceptorScreenOptions;
import com.ashley.cplots.team.RegionTeam;
import com.calemi.ccore.api.general.Location;
import com.calemi.ccore.api.general.helper.ItemHelper;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.TeamManager;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraftforge.network.NetworkHooks;

public class RentAcceptorBlock extends BaseEntityBlock {

    public RentAcceptorBlock() {
        super(Properties.of().mapColor(MapColor.STONE).sound(SoundType.WOOD).strength(-1.0F, 3600000.0F));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {

        Location location = new Location(level, pos);

        if (location.getBlockEntity() instanceof RentAcceptorBlockEntity rentAcceptor) {

            if (player.isCreative()) {
                if (player.isCrouching()) {
                    if (!level.isClientSide()) {
                        rentAcceptor.setChanged();
                        NetworkHooks.openScreen((ServerPlayer) player, rentAcceptor, buf -> {
                            buf.writeBlockPos(pos);
                        });
                    }
                } else {
                    if (level.isClientSide()) {
                        openOptionsGui(player, hand, rentAcceptor);
                    }
                }
            } else {
                if (!level.isClientSide()) {
                    if (CPlots.isModLoaded("ftbteams")) {  // Ensure FTBTeams is loaded before using its API
                        TeamManager manager = FTBTeamsAPI.api().getManager();
                        if (manager != null) {
                            RegionTeam team = rentAcceptor.getResidentTeam();
                            if (team == null || team.isMember(player)) {
                                rentAcceptor.setChanged();
                                NetworkHooks.openScreen((ServerPlayer) player, rentAcceptor, buf -> {
                                    buf.writeBlockPos(pos);
                                });
                            } else {
                                player.displayClientMessage(Component.literal(ChatFormatting.RED + "This plot is owned by the team: ").append(team.getName()), false);
                                player.displayClientMessage(Component.literal(ChatFormatting.RED + "Total price of plot: ").append(CurrencyHelper.formatCurrency(rentAcceptor.costToFillRentTime, true).getString()), false);
                                player.displayClientMessage(Component.literal(ChatFormatting.RED + "Time left on their rent: ").append(rentAcceptor.getFormattedTime(rentAcceptor.getRemainingRentSeconds())), false);
                            }
                        }
                    } else {
                        // If FTBTeams is not loaded, just open the screen normally without team checks
                        rentAcceptor.setChanged();
                        NetworkHooks.openScreen((ServerPlayer) player, rentAcceptor, buf -> {
                            buf.writeBlockPos(pos);
                        });
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.FAIL;
    }


    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {

        if (!state.is(newState.getBlock())) {

            BlockEntity blockentity = level.getBlockEntity(pos);

            if (blockentity instanceof BlockEntityContainerBase blockEntity) {

                Location spawnLocation = new Location(level, pos);
                for (ItemStack stack : blockEntity.getItems()) {
                    ItemHelper.spawnStackAtLocation(spawnLocation, stack, 0); // 0 for default delay or specify delay as needed
                }
            }

            super.onRemove(state, level, pos, newState, isMoving);
        }
    }

    @OnlyIn(Dist.CLIENT)
    private void openOptionsGui(Player player, InteractionHand hand, RentAcceptorBlockEntity rentAcceptor) {
        Minecraft.getInstance().setScreen(new RentAcceptorScreenOptions(player, hand, rentAcceptor));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return BlockEntityRegistry.RENT_ACCEPTOR.get().create(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        return createTickerHelper(blockEntityType, BlockEntityRegistry.RENT_ACCEPTOR.get(), RentAcceptorBlockEntity::tick);
    }

    @Override
    public RenderShape getRenderShape(BlockState pState) {
        return RenderShape.MODEL;
    }
}