package com.ashley.cplots.api.util;

import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.screen.menu.RentAcceptorMenu;
import com.calemi.ccore.api.blockentity.BaseContainerBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

public class RentAcceptorWrapper extends BaseContainerBlockEntity {

    private final RentAcceptorBlockEntity rentAcceptor;

    public RentAcceptorWrapper(RentAcceptorBlockEntity rentAcceptor) {
        super(rentAcceptor != null ? rentAcceptor.getType() : null,
                rentAcceptor != null ? rentAcceptor.getBlockPos() : null,
                rentAcceptor != null ? rentAcceptor.getBlockState() : null);

        if (rentAcceptor == null) {
            System.err.println("[ERROR] RentAcceptorBlockEntity is null in RentAcceptorWrapper constructor!");
            throw new IllegalArgumentException("RentAcceptorBlockEntity cannot be null");
        }

        this.rentAcceptor = rentAcceptor;
    }


    @Override
    public int getContainerSize() {
        return 0;
    }

    @Override
    public AbstractContainerMenu createMenu(int containerID, Inventory playerInv, Player player) {
        return new RentAcceptorMenu(containerID, playerInv, rentAcceptor);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.rent_acceptor");
    }

    public RentAcceptorBlockEntity getRentAcceptor() {
        return rentAcceptor;
    }

    @Override
    public boolean stillValid(Player player) {
        return rentAcceptor.stillValid(player);
    }
}
