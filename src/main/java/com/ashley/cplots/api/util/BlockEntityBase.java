package com.ashley.cplots.api.util;

import com.ashley.cplots.api.Location;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public abstract class BlockEntityBase extends BlockEntity {

    public BlockEntityBase(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /**
     * Returns the location of this BlockEntity.
     */
    public Location getLocation() {
        return new Location(this.getLevel(), this.getBlockPos());
    }

    /**
     * Marks this BlockEntity as updated and notifies the world.
     */
    public void markUpdated() {
        if (this.level != null) {
            this.setChanged(); // Mark as changed
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    /**
     * Handles data packets received from the client.
     */
    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, net.minecraft.core.HolderLookup.Provider registries) {
        if (pkt.getTag() != null) {
            this.loadAdditional(pkt.getTag(), registries);
        }
    }

    /**
     * Handles update tags for this BlockEntity.
     */
    @Override
    public void handleUpdateTag(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        this.loadAdditional(tag, registries);
    }

    /**
     * Gets the packet for synchronizing data to the client.
     */
    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * Saves custom BlockEntity data using saveAdditional().
     */
    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        this.saveAdditional(tag, registries); // Save custom data
        return tag;
    }

    /**
     * Gets this BlockEntity's additional data as a CompoundTag.
     */
    public CompoundTag getTileData() {
        var registries = level.registryAccess();
        CompoundTag tag = new CompoundTag();
        this.saveAdditional(tag, registries);
        return tag;
    }
}
