package com.ashley.cplots.api.util.helper;

import com.ashley.cplots.api.Location;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.DispensibleContainerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidUtil;

/** Preflight registered fluid behaviors before they can mutate either the world or container. */
public final class PlotDispenserRules {
    private PlotDispenserRules() { }
    public static boolean allows(BlockSource source, ItemStack stack) {
        var item = stack.getItem();
        if (!allowsWorldAction(source, item)) return false;
        boolean capability = FluidUtil.getFluidHandler(stack).isPresent();
        if (!(item instanceof BucketItem) && !(item instanceof DispensibleContainerItem) && !capability) return true;
        var level = source.level();
        var target = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
        if (!PlotFluidRules.canFlow(level, source.pos(), target)) return false;
        var location = new Location(level, target);
        if (RegionHelper.handleEventCancellation(null, level, null, location, 2)) return false;
        // A bucket has a known direction. Other fluid-capable behaviors may fill or empty,
        // including partially filled containers, so both world permissions must be available.
        boolean pickup = item instanceof BucketItem bucket ? bucket.content == Fluids.EMPTY : capability;
        boolean place = item instanceof BucketItem bucket ? bucket.content != Fluids.EMPTY : true;
        if (pickup && RegionHelper.handleEventCancellation(null, level, null, location, 0)) return false;
        if (place && RegionHelper.handleEventCancellation(null, level, null, location, 1)) return false;
        var state = level.getBlockState(target);
        return !place || state.isAir() || state.liquid() || state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlockContainer
                || !RegionHelper.handleEventCancellation(null, level, null, location, 0);
    }

    /**
     * TNT, fire and spawn eggs act on the cell in front of the dispenser with nobody's permissions.
     * They need anonymous placement rights there (and use rights for flint and steel, which also
     * lights TNT, candles and campfires). Fire charges fly on; their impact is guarded separately.
     */
    private static boolean allowsWorldAction(BlockSource source, net.minecraft.world.item.Item item) {
        boolean tnt = item instanceof net.minecraft.world.item.BlockItem block && block.getBlock() instanceof net.minecraft.world.level.block.TntBlock;
        boolean flint = item instanceof net.minecraft.world.item.FlintAndSteelItem;
        boolean fireCharge = item instanceof net.minecraft.world.item.FireChargeItem;
        boolean egg = item instanceof net.minecraft.world.item.SpawnEggItem;
        // Entities and blocks that dispensers place: armor stands, boats, minecarts, shulker boxes, pumpkins and skulls.
        boolean placed = item instanceof net.minecraft.world.item.ArmorStandItem || item instanceof net.minecraft.world.item.BoatItem
                || item instanceof net.minecraft.world.item.MinecartItem
                || item instanceof net.minecraft.world.item.BlockItem placedBlock
                && (placedBlock.getBlock() instanceof net.minecraft.world.level.block.ShulkerBoxBlock
                || placedBlock.getBlock() instanceof net.minecraft.world.level.block.CarvedPumpkinBlock
                || placedBlock.getBlock() instanceof net.minecraft.world.level.block.AbstractSkullBlock);
        // Bone meal grows and honeycomb waxes the block in front: a use of that block.
        boolean used = flint || item instanceof net.minecraft.world.item.BoneMealItem || item instanceof net.minecraft.world.item.HoneycombItem;
        if (!tnt && !fireCharge && !egg && !placed && !used) return true;
        var level = source.level();
        var location = new Location(level, source.pos().relative(source.state().getValue(DispenserBlock.FACING)));
        if ((tnt || flint || fireCharge || egg || placed) && RegionHelper.handleEventCancellation(null, level, null, location, 1)) return false;
        return !used || !RegionHelper.handleEventCancellation(null, level, null, location, 2);
    }
}
