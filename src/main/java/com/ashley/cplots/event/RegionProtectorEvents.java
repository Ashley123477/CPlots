package com.ashley.cplots.event;

import com.ashley.ceconomynextgen.block.TradingPostBlock;
import com.ashley.ceconomynextgen.block.entity.TradingPostBlockEntity;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.NotifyHelper;
import com.ashley.cplots.api.util.helper.RegionHelper;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.file.PlotBlockPlaceLimitFile;
import com.ashley.cplots.main.CPlots;
import com.ashley.cplots.main.CPlotsRef;
import com.calemi.ccore.api.general.Location;
import com.calemi.ccore.api.general.helper.LogHelper;
import com.simibubi.create.content.equipment.wrench.WrenchItem;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import de.maxhenkel.car.entity.car.base.EntityCarBase;
import de.maxhenkel.corpse.entities.CorpseEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerSetSpawnEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlock;
import xyz.przemyk.simpleplanes.entities.PlaneEntity;

public class RegionProtectorEvents {

    //-----------------------------------------------------------------------------------------------------------------------------------------------\\

    //RULE 0: BLOCK BREAKING CHECKS

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkBlockBreak(BlockEvent.BreakEvent event) {
        Level level = (Level) event.getLevel();
        Location location = new Location(level, event.getPos());
        Player player = event.getPlayer();

        if (RegionHelper.handleEventCancellation(event, level, player, location, 0)) {
            sendErrorMessage(player);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkBlockAttack(PlayerInteractEvent.LeftClickBlock event) {
        Level level = event.getLevel(); // Directly use getLevel() without a cast or check
        Location location = new Location(level, event.getPos());
        Player player = event.getEntity(); // Correct method to get the player in newer Forge versions

        if (RegionHelper.handleEventCancellation(event, level, player, location, 0)) {
            sendErrorMessage(player);
            event.setCanceled(true);
        }
    }


    //-----------------------------------------------------------------------------------------------------------------------------------------------\\

    //RULE 1: BLOCK PLACING CHECKS

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkBlockPlace(BlockEvent.EntityPlaceEvent event) {

        Level level = (Level) event.getLevel();
        Location location = new Location(level, event.getPos());
        Entity entity = event.getEntity();

        if (entity instanceof Player player) {

            RegionProfile profile = RegionHelper.getPrioritizedRegionProfile(location, 1);
            Block blockBeingPlaced = event.getPlacedBlock().getBlock();

            if (player.isCreative()) {
                return;
            }

            if (profile != null) {

                //DEPLOYER CONDITION
                if (CPlots.isModLoaded("create")) {
                    if (player instanceof DeployerFakePlayer deployer) {
                        if (profile.getType() == RegionProfile.Type.NONE) {
                            event.setCanceled(true);
                        }
                        return;
                    }
                }

                if (profile.getType() == RegionProfile.Type.RESIDENTIAL) {

                    if (blockBeingPlaced instanceof TradingPostBlock) {
                        player.displayClientMessage(Component.literal(ChatFormatting.RED + "You cannot place a Trading Post in a residential plot!"), false);
                        event.setCanceled(true);
                        return;
                    }
                }

                //COUNT BLOCK LIMIT
                PlotBlockPlaceLimitFile.BlockPlaceLimitEntry limitEntry = PlotBlockPlaceLimitFile.getEntry(blockBeingPlaced);

                if (limitEntry != null) {

                    AABB region = profile.getRegion();
                    int blockLimit = limitEntry.getLimit(profile.getSize().getX() * profile.getSize().getY() * profile.getSize().getZ());
                    int blockCount = 0;

                    for (int x = 0; x < region.getXsize(); x++) {
                        for (int y = 0; y < region.getYsize(); y++) {
                            for (int z = 0; z < region.getZsize(); z++) {

                                int xRelative = (int) region.minX + x;
                                int yRelative = (int) region.minY + y;
                                int zRelative = (int) region.minZ + z;

                                BlockState blockStateInPlot = level.getBlockState(new BlockPos(xRelative, yRelative, zRelative));
                                Block blockInPlot = blockStateInPlot.getBlock();

                                if (blockInPlot == blockBeingPlaced) {

                                   // if (CPlots.isModLoaded("ccrime") && blockInPlot instanceof BlockBushPlant) {

                                   //     if (!blockStateInPlot.getValue(BlockBushPlant.ROOT)) {
                                   //         continue;
                                  //      }
                                  //  }

                                  //  blockCount++;
                                }

                                if (blockCount > blockLimit) {
                                    sendErrorMessage(player, blockBeingPlaced.getName().getString() + " Limit Reached: " + (blockCount - 1) + " / " + blockLimit);
                                    event.setCanceled(true);
                                    return;
                                }
                            }
                        }
                    }

                    sendWarnMessage(player, blockBeingPlaced.getName().getString() + " Limit: " + blockCount + " / " + blockLimit);
                }
            }

            if (RegionHelper.handleEventCancellation(event, level, player, location, 1)) {
                event.setCanceled(true);
                sendErrorMessage(player);
            }
        }
    }



    //-----------------------------------------------------------------------------------------------------------------------------------------------\\

    //RULE 2: BLOCK USING CHECKS

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkBlockUse(PlayerInteractEvent.RightClickBlock event) {

        Level level = event.getLevel(); // Updated for Forge 1.20.1
        Location location = new Location(level, event.getPos());
        Player player = event.getEntity(); // Updated method for getting the player in 1.20.1
        ItemStack mainHand = player.getMainHandItem();
        ItemStack offHand = player.getOffhandItem();

        LogHelper.log(CPlotsRef.MODNAME, location.getBlock());

        // BACKPACK CONDITION (Only if Sophisticated Backpacks is installed)
        if (CPlots.isModLoaded("sophisticatedbackpacks")) {
            if (location.getBlock() instanceof BackpackBlock && player.isShiftKeyDown()) {
                // CHECK BLOCK BREAK
                if (RegionHelper.handleEventCancellation(event, level, player, location, 0)) {
                    event.setUseBlock(Event.Result.DENY);
                    event.setUseItem(Event.Result.DENY);
                    event.setCanceled(true);
                    sendErrorMessage(player);
                }
                return;
            }
        }

        // DEPLOYER CONDITION (Only if Create is installed)
        if (CPlots.isModLoaded("create")) {
            if (player instanceof DeployerFakePlayer deployer) {
                RegionProfile profile = RegionHelper.getPrioritizedRegionProfile(location, 2);

                if (profile != null && profile.getType() == RegionProfile.Type.NONE) {
                    event.setUseBlock(Event.Result.DENY);
                    event.setUseItem(Event.Result.DENY);
                    event.setCanceled(true);
                    sendErrorMessage(player);
                }
                return;
            }

            // CREATE WRENCH CONDITION
            if (mainHand.getItem() instanceof WrenchItem && player.isCrouching()) {
                // CHECK BLOCK BREAK
                if (RegionHelper.handleEventCancellation(event, level, player, location, 0)) {
                    event.setUseBlock(Event.Result.DENY);
                    event.setUseItem(Event.Result.DENY);
                    event.setCanceled(true);
                    sendErrorMessage(player);
                }
                return;
            }
        }

        // RENT ACCEPTOR CONDITION
        if (location.getBlockEntity() instanceof RentAcceptorBlockEntity) {
            return; // Skip further checks for rent acceptors
        }

        boolean foundAllow = false;

        // Check adjacent blocks for allowed interactions
        for (Direction direction : Direction.values()) {
            // Get the adjacent BlockPos based on the current BlockPos and the Direction
            BlockPos adjacentPos = location.getBlockPos().relative(direction);

            // Create a new Location for the adjacent block
            Location adjacentLocation = new Location(level, adjacentPos);

            // Check if the interaction event is cancelled for the adjacent location
            if (!RegionHelper.handleEventCancellation(event, level, player, adjacentLocation, 2)) {
                foundAllow = true;
            }
        }

        if (foundAllow) {
            // Interaction is allowed only if the player is crouching and holding a BlockItem
            if (!(player.getItemInHand(event.getHand()).getItem() instanceof BlockItem) || !player.isCrouching()) {
                if (RegionHelper.handleEventCancellation(event, level, player, location, 2)) {
                    event.setUseBlock(Event.Result.DENY);
                    event.setUseItem(Event.Result.DENY);
                    event.setCanceled(true);
                    sendErrorMessage(player, "Couldn't place! Try crouching.");
                }
            }
        } else {
            // Interaction is denied if no adjacent block allows it
            if (RegionHelper.handleEventCancellation(event, level, player, location, 2)) {
                event.setUseBlock(Event.Result.DENY);
                event.setUseItem(Event.Result.DENY);
                event.setCanceled(true);
                sendErrorMessage(player);
            }
        }
    }



    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkBucketUse(FillBucketEvent event) {

        // Get the level (world) from the event
        Level level = event.getLevel();

        // Convert the Vec3 from the target to a BlockPos
        BlockPos locationPos = new BlockPos(
                (int) event.getTarget().getLocation().x(),
                (int) event.getTarget().getLocation().y(),
                (int) event.getTarget().getLocation().z()
        );

        // Get the player entity from the event
        Player player = event.getEntity();

        // Check if the player is in creative mode
        if (player.isCreative()) {
            return;
        }

        // Call the checkBucket method
        checkBucket(event, level, new Location(level, locationPos), player, InteractionHand.MAIN_HAND);
    }


    private void checkBucket(FillBucketEvent event, Level level, Location location, Player player, InteractionHand hand) {

        if (player.getItemInHand(hand).getItem() instanceof BucketItem bucket) {

            if (RegionHelper.handleEventCancellation(event, level, player, location, 2)) {
                sendErrorMessage(player);
                event.setCanceled(true);
            }
        }

        else if (hand == InteractionHand.MAIN_HAND) checkBucket(event, level, location, player, InteractionHand.OFF_HAND);
    }

    //-----------------------------------------------------------------------------------------------------------------------------------------------\\

    //RULE 3: ENTITY HURTING CHECKS

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkEntityHurt(AttackEntityEvent event) {

        Entity damager = event.getEntity();
        Entity target = event.getTarget();

        // Use getCommandSenderWorld() to retrieve the level
        Level level = damager.getCommandSenderWorld();
        Location location = new Location(target);

        // Check if the target is from the Car mod
        if (CPlots.isModLoaded("car") && target instanceof EntityCarBase) {
            return;
        }

        // Check if the target is from the SimplePlanes mod
        if (CPlots.isModLoaded("simpleplanes") && target instanceof PlaneEntity) {
            return;
        }

        // Handle the case where the damager is a player and the target is not a player
        if (damager instanceof Player player && !(target instanceof Player)) {
            if (RegionHelper.handleEventCancellation(event, level, player, location, 3)) {
                sendErrorMessage(player);
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkArrowImpact(ProjectileImpactEvent event) {
        Entity projectile = event.getEntity();

        // Only handle Arrow projectiles
        if (projectile instanceof net.minecraft.world.entity.projectile.Arrow arrow) {
            Level level = projectile.getCommandSenderWorld();

            // Check if the projectile hit an entity
            if (event.getRayTraceResult() instanceof EntityHitResult entityHitResult) {
                Entity target = entityHitResult.getEntity();
                Location location = new Location(target);

                // Get the shooter (owner) of the arrow
                Entity shooterEntity = arrow.getOwner();

                // Ensure the shooter exists and is a player
                if (shooterEntity instanceof Player player) {
                    // Check if Rule 3 applies to this interaction
                    if (RegionHelper.handleEventCancellation(event, level, player, location, 3)) {
                        sendErrorMessage(player);
                        event.setCanceled(true);
                    }
                }
            }
        }
    }



    //-----------------------------------------------------------------------------------------------------------------------------------------------\\

    //RULE 4: ENTITY INTERACTING CHECKS

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkEntityInteract(PlayerInteractEvent.EntityInteract event) {

        // Retrieve the level (world) and player from the event
        Level level = event.getLevel(); // Updated for Forge 1.20.1
        Location location = new Location(level, event.getPos());
        Player player = event.getEntity();

        // Check if the target is from the Car mod
        if (CPlots.isModLoaded("car") && event.getTarget() instanceof EntityCarBase) {
            return;
        }

        // Check if the target is from the SimplePlanes mod
        if (CPlots.isModLoaded("simpleplanes") && event.getTarget() instanceof PlaneEntity) {
            return;
        }

        // Check if the target is from the Corpse mod
        if (CPlots.isModLoaded("corpse") && event.getTarget() instanceof CorpseEntity) {
            return;
        }

        // Deployer condition (Only if Create mod is installed)
        if (CPlots.isModLoaded("create") && player instanceof DeployerFakePlayer deployer) {
            RegionProfile profile = RegionHelper.getPrioritizedRegionProfile(location, 4);

            if (profile != null && profile.getType() == RegionProfile.Type.NONE) {
                event.setCanceled(true);
            }

            return;
        }

        // Handle general region interaction cancellation
        if (RegionHelper.handleEventCancellation(event, level, player, location, 4)) {
            if (event.getHand() == InteractionHand.MAIN_HAND) {
                sendErrorMessage(player);
            }
            event.setCanceled(true);
        }
    }


    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkEntityInteract(PlayerInteractEvent.EntityInteractSpecific event) {

        // Retrieve the level (world) and player from the event
        Level level = event.getLevel(); // Updated for Forge 1.20.1
        Location location = new Location(level, event.getPos());
        Player player = event.getEntity();

        // Check if the target is from the Car mod
        if (CPlots.isModLoaded("car") && event.getTarget() instanceof EntityCarBase) {
            return;
        }

        // Check if the target is from the SimplePlanes mod
        if (CPlots.isModLoaded("simpleplanes") && event.getTarget() instanceof PlaneEntity) {
            return;
        }

        // Handle region interaction cancellation
        if (RegionHelper.handleEventCancellation(event, level, player, location, 4)) {
            if (event.getHand() == InteractionHand.MAIN_HAND) {
                sendErrorMessage(player);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }


    //-----------------------------------------------------------------------------------------------------------------------------------------------\\

    //RULE 5: PVP CHECKS

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkPVP(AttackEntityEvent event) {

        Entity targetEntity = event.getTarget();
        Entity sourceEntity = event.getEntity();

        if (!(targetEntity instanceof Player) || !(sourceEntity instanceof Player sourcePlayer)) {
            return;
        }

        Location targetLocation = new Location(targetEntity);
        Location sourceLocation = new Location(sourceEntity);

        RegionProfile targetProfile = RegionHelper.getPrioritizedRegionProfile(targetLocation, 5);
        RegionProfile sourceProfile = RegionHelper.getPrioritizedRegionProfile(sourceLocation, 5);

        if (targetProfile != null && targetProfile.getRuleSet().ruleSets[5] == RegionRuleSet.RuleOverrideType.PREVENT) {
            sendErrorMessage(sourcePlayer);
            event.setCanceled(true);
            return;
        }

        if (sourceProfile != null && sourceProfile.getRuleSet().ruleSets[5] == RegionRuleSet.RuleOverrideType.PREVENT) {
            sendErrorMessage(sourcePlayer);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkProjectileImpact(ProjectileImpactEvent event) {

        // Retrieve the projectile entity
        Entity projectile = event.getEntity();

        // Get the level (world) from the projectile
        Level level = projectile.level(); // Updated for Forge 1.20.1

        // Convert the Vec3 position from the RayTraceResult to a BlockPos
        BlockPos locationPos = new BlockPos(
                (int) event.getRayTraceResult().getLocation().x(),
                (int) event.getRayTraceResult().getLocation().y(),
                (int) event.getRayTraceResult().getLocation().z()
        );

        // Create a Location object
        Location location = new Location(level, locationPos);

        // Handle region interaction cancellation
        if (RegionHelper.handleEventCancellation(event, level, null, location, 5)) {
            // Even though setCanceled is deprecated, it remains functional
            event.setCanceled(true);
        }
    }

    //-----------------------------------------------------------------------------------------------------------------------------------------------\\

    //MISC CHECKS

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkSetSpawn(PlayerSetSpawnEvent event) {

        Player player = event.getEntity(); // Use getEntity() to get the player
        Level level = player.level(); // Use level() for the player's world
        BlockPos spawnPos = event.getNewSpawn();

        // If the spawn position is null, exit early
        if (spawnPos == null) {
            return;
        }

        Location location = new Location(level, spawnPos);

        RegionProfile profile = RegionHelper.getPrioritizedRegionProfile(location, 2);

        // Allow creative players to bypass this restriction
        if (player.isCreative()) {
            return;
        }

        if (profile != null) {
            if (profile.getType() == RegionProfile.Type.COMMERCIAL) {
                // Display an error message to the player
                player.displayClientMessage(Component.literal(ChatFormatting.RED + "You cannot set your spawn in a commercial plot!"), false);
                event.setCanceled(true); // Cancel the event
            }
        }
    }

    //-----------------------------------------------------------------------------------------------------------------------------------------------\\

    private void sendWarnMessage(Player player, String message) {
        NotifyHelper.warnHotbar(player, message);
    }

    private void sendErrorMessage(Player player, String message) {
        NotifyHelper.errorHotbar(player, message);
    }

    private void sendErrorMessage(Player player) {
        NotifyHelper.errorHotbar(player, "You cannot do that in this area!");
    }
}