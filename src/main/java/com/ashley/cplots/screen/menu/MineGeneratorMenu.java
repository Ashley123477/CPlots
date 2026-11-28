package com.ashley.cplots.screen.menu;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.registry.ScreenHandlerTypeRegistry;
import com.ashley.cplots.api.menu.MenuBlockBase;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.Level;

public class MineGeneratorMenu extends MenuBlockBase {

    public MineGeneratorMenu(int containerID, Inventory playerInv, MineGeneratorBlockEntity mineGenerator) {
        super(ScreenHandlerTypeRegistry.MINE_GENERATOR.get(), containerID, mineGenerator);

        // Add slots for the Mine Generator inventory
        for (int rowY = 0; rowY < 3; ++rowY) {
            for (int rowX = 0; rowX < 9; ++rowX) {
                addSlot(new Slot(mineGenerator, rowX + rowY * 9, 8 + rowX * 18, rowY * 18 + 15) {
                    @Override public boolean mayPlace(net.minecraft.world.item.ItemStack stack) { return mineGenerator.canPlaceItem(getContainerSlot(), stack); }
                });
            }
        }

        // Add player inventory slots
        addPlayerInventory(playerInv, 73);
    }

    public MineGeneratorMenu(int containerID, Inventory playerInv, BlockPos pos) {
        // Retrieve the block entity from the player's level
        this(containerID, playerInv, getBlockEntity(playerInv.player.level(), pos));
    }

    /**
     * Retrieves the block entity at the given position, casting it to BlockEntityMineGenerator.
     *
     * @param level The current level (world).
     * @param pos   The position of the block entity.
     * @return The BlockEntityMineGenerator instance.
     * @throws IllegalStateException If the block entity at the position is not a BlockEntityMineGenerator.
     */
    private static MineGeneratorBlockEntity getBlockEntity(Level level, BlockPos pos) {
        return (MineGeneratorBlockEntity) level.getBlockEntity(pos);
    }

    @Override
    public int getContainerSize() {
        return 27;
    }
    @Override public boolean stillValid(net.minecraft.world.entity.player.Player player) {
        return super.stillValid(player) && (player.level().isClientSide || com.ashley.cplots.packet.PacketAccess.isAdministrator(player));
    }
}
