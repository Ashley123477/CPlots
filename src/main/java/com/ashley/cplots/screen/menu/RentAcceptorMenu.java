package com.ashley.cplots.screen.menu;

import com.ashley.cplots.api.util.RentAcceptorWrapper;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.registry.ScreenHandlerTypeRegistry;
import com.calemi.ccore.api.blockentity.BaseContainerBlockEntity;
import com.calemi.ccore.api.menu.MenuBlockBase;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;

public class RentAcceptorMenu extends MenuBlockBase {

    public RentAcceptorMenu(int containerID, Inventory playerInv, RentAcceptorBlockEntity rentAcceptor) {
        super(ScreenHandlerTypeRegistry.RENT_ACCEPTOR.get(), containerID, new RentAcceptorWrapper(rentAcceptor));
        addPlayerInventory(playerInv, 54);
    }

    public RentAcceptorMenu(int containerID, Inventory playerInv, BlockPos pos) {
        this(containerID, playerInv, (RentAcceptorBlockEntity) playerInv.player.level().getBlockEntity(pos));
    }

    @Override
    public int getContainerSize() {
        return 0;
    }
}