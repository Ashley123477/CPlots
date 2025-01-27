package com.ashley.cplots.tab;


import com.ashley.cplots.main.CPlots;
import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.registry.ItemRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;


public class CPTab {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(BuiltInRegistries.CREATIVE_MODE_TAB.key(), CPlotsRef.MOD_ID);


    public static final RegistryObject<CreativeModeTab> TAB_MAIN = CREATIVE_TABS.register("tab_main", () -> CreativeModeTab.builder()
            .icon(() -> new ItemStack(BlockRegistry.MINE_GENERATOR.get())) // Tab icon
            .title(Component.translatable("itemGroup.cplots.tabMain")) // Tab title
            .displayItems((parameters, output) -> {
                // Add all items
                ItemRegistry.ITEMS.getEntries().forEach(item -> {
                    try {
                        if (!shouldExclude(item.getId().toString())) {
                            ItemStack stack = new ItemStack(item.get(), 1);
                            output.accept(stack);
                        }
                    } catch (Exception e) {
                        if (CPlots.isDebugMode()){
                            CPlots.LOGGER.error("Failed to add item to creative tab: " + item.getId(), e);
                        }
                }
                });

                // Add all blocks
                BlockRegistry.BLOCKS.getEntries().forEach(block -> {
                    try {
                        if (!shouldExclude(block.getId().toString()) && block.get().asItem() != null) {
                            ItemStack stack = new ItemStack(block.get().asItem(), 1);
                            output.accept(stack);
                        }
                    } catch (Exception e) {
                        if (CPlots.isDebugMode()) {
                            CPlots.LOGGER.error("Failed to add block to creative tab: " + block.getId(), e);
                        }
                    }
                });
            })
            .build()
    );
    /**
     * Determines whether an item or block should be excluded from the creative tab.
     *
     * @param id The registry ID of the item or block.
     * @return True if the item/block should be excluded; false otherwise.
     */
    private static boolean shouldExclude(String id) {
        return
                id.equals("ceconomy:copper_coin_stack"); //||

    }
}
