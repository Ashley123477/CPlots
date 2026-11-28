package com.ashley.cplots.api.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.Nameable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public abstract class BlockEntityContainerBase extends BlockEntityBase implements Container, MenuProvider, Nameable {

    public NonNullList<ItemStack> items;
    private final java.util.List<CompoundTag> unresolvedItems = new java.util.ArrayList<>();

    public boolean hasUnresolvedInventory() { return !unresolvedItems.isEmpty(); }
    public boolean isInventorySlotUnresolved(int slot) {
        return unresolvedItems.stream().anyMatch(tag -> tag.contains("Slot", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC)
                && (tag.getInt("Slot") & 255) == slot);
    }

    public BlockEntityContainerBase(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.items = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);
    }

    protected abstract Component getDefaultName();

    public NonNullList<ItemStack> getItems() {
        return items;
    }

    public BlockPos getBlockPosLocation() {
        return this.worldPosition;
    }


    @Override
    public Component getName() {
        return getDefaultName();
    }

    @Override
    public Component getDisplayName() {
        return getName();
    }

    @Override
    public ItemStack getItem(int index) {
        return items.get(index);
    }

    @Override
    public ItemStack removeItem(int index, int count) {
        ItemStack stack = ContainerHelper.removeItem(items, index, count);
        if (!stack.isEmpty()) {
            setChanged();
        }
        return stack;
    }

    @Override
    public ItemStack removeItemNoUpdate(int index) {
        return ContainerHelper.takeItem(items, index);
    }

    @Override
    public void setItem(int index, ItemStack stack) {
        if (isInventorySlotUnresolved(index)) throw new IllegalStateException("Resolve preserved CPlots inventory slot before editing: " + index);
        items.set(index, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.level == null || this.level.getBlockEntity(this.worldPosition) != this) {
            return false;
        }
        return player.distanceToSqr(
                this.worldPosition.getX() + 0.5D,
                this.worldPosition.getY() + 0.5D,
                this.worldPosition.getZ() + 0.5D
        ) <= 64.0D;
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    @Override
    protected void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);
        unresolvedItems.clear();
        // Decode only native item stacks. ID mappings/component conversion belong
        // upstream; unknown or unconverted entries must survive our next save.
        for (net.minecraft.nbt.Tag raw : tag.getList("Items", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) raw;
            int slot = entry.getInt("Slot") & 255;
            boolean validSlot = entry.contains("Slot", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) && slot < items.size();
            boolean nativeFormat = entry.contains("count", net.minecraft.nbt.Tag.TAG_INT);
            // Accept only a complete codec result; partial decoding could silently
            // remove unknown data components from an otherwise registered item.
            var decoded = validSlot && nativeFormat ? ItemStack.CODEC.parse(registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), entry).result() : java.util.Optional.<ItemStack>empty();
            if (decoded.isPresent() && !decoded.get().isEmpty() && !isInventorySlotUnresolved(slot) && items.get(slot).isEmpty()) {
                items.set(slot, decoded.get());
            } else {
                // Ambiguous duplicate slots are also retained without choosing a winner.
                if (validSlot && !items.get(slot).isEmpty()) {
                    CompoundTag prior = (CompoundTag) items.get(slot).save(registries);
                    prior.putByte("Slot", (byte) slot); unresolvedItems.add(prior); items.set(slot, ItemStack.EMPTY);
                }
                unresolvedItems.add(entry.copy());
                com.ashley.cplots.main.CPlots.LOGGER.error("Preserved unresolved CPlots inventory at {} slot {}: {}. Resolve its native item format/registration before use.", worldPosition, slot, entry.getString("id"));
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        if (!unresolvedItems.isEmpty()) {
            var saved = tag.getList("Items", net.minecraft.nbt.Tag.TAG_COMPOUND);
            unresolvedItems.forEach(entry -> saved.add(entry.copy()));
            tag.put("Items", saved);
        }
    }
}
