package com.ashley.cplots.tab;

import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.registry.BlockRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class CPTab {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CPlotsRef.MOD_ID);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB_MAIN = CREATIVE_TABS.register("tab_main", () -> CreativeModeTab.builder()
            .icon(() -> new ItemStack(BlockRegistry.MINE_GENERATOR.get()))
            .title(Component.translatable("itemGroup.cplots.tabMain"))
            .displayItems((parameters, output) -> BlockRegistry.ITEMS.getEntries().forEach(item -> output.accept(item.get())))
            .build());
}
