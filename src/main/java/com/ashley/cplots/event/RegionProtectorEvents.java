package com.ashley.cplots.event;

import com.ashley.ceconomy.block.TradingPostBlock;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.NotifyHelper;
import com.ashley.cplots.api.util.helper.RegionHelper;
import com.ashley.cplots.api.util.helper.PlotBlockCounter;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.file.PlotBlockPlaceLimitFile;
import com.ashley.cplots.main.CPlots;
import com.ashley.cplots.api.Location;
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
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;

public class RegionProtectorEvents {

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkMobBlockDestruction(net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent event) {
        if(!com.ashley.cplots.api.util.helper.PlotMobGriefRules.allows(event.getEntity(),event.getPos(),event.getState())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkFarmlandTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide) return;
        Player player = event.getEntity() instanceof Player actor ? actor : null;
        if (RegionHelper.handleEventCancellation(event,level,player,new Location(level,event.getPos()),0)
                || !level.getBlockState(event.getPos().above()).isAir()
                && RegionHelper.handleEventCancellation(event,level,player,new Location(level,event.getPos().above()),0)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void checkHarmfulEffect(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable event) {
        if (!com.ashley.cplots.api.util.helper.PlotEffectRules.allows(event.getEffectSource(),event.getEntity(),event.getEffectInstance().getEffect().value()))
            event.setResult(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkBucketUse(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (com.ashley.cplots.packet.PacketAccess.isAdministrator(player) || !(event.getItemStack().getItem() instanceof BucketItem bucket)) return;
        boolean empty = bucket.content == net.minecraft.world.level.material.Fluids.EMPTY;
        var start = player.getEyePosition();
        var end = start.add(player.getLookAngle().scale(player.blockInteractionRange()));
        var hit = event.getLevel().clip(new net.minecraft.world.level.ClipContext(start, end,
                net.minecraft.world.level.ClipContext.Block.OUTLINE,
                empty ? net.minecraft.world.level.ClipContext.Fluid.SOURCE_ONLY : net.minecraft.world.level.ClipContext.Fluid.NONE, player));
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return;
        BlockPos target = hit.getBlockPos();
        boolean denied = RegionHelper.handleEventCancellation(event, event.getLevel(), player, new Location(event.getLevel(), target), 2);
        if (empty) {
            denied |= RegionHelper.handleEventCancellation(event, event.getLevel(), player, new Location(event.getLevel(), target), 0);
        } else {
            var state = event.getLevel().getBlockState(target);
            boolean waterlog = state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlockContainer container
                    && container.canPlaceLiquid(player, event.getLevel(), target, state, bucket.content);
            BlockPos destination = waterlog ? target : target.relative(hit.getDirection());
            var location = new Location(event.getLevel(), destination);
            denied |= RegionHelper.handleEventCancellation(event, event.getLevel(), player, location, 2)
                    | RegionHelper.handleEventCancellation(event, event.getLevel(), player, location, 1);
            var replaced = event.getLevel().getBlockState(destination);
            if (!waterlog && !replaced.isAir() && !replaced.liquid() && replaced.canBeReplaced(bucket.content))
                denied |= RegionHelper.handleEventCancellation(event, event.getLevel(), player, location, 0);
        }
        if (denied) { event.setCanceled(true); event.setCancellationResult(InteractionResult.FAIL); sendErrorMessage(player); }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkExplosion(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        var level = event.getLevel();
        if (level.isClientSide) return;
        Player owner = event.getExplosion().getIndirectSourceEntity() instanceof Player player ? player : null;
        event.getAffectedBlocks().removeIf(pos -> RegionHelper.handleEventCancellation(event, level, owner, new Location(level, pos), 0)
                || owner != null && level.getBlockEntity(pos) instanceof com.ashley.ceconomy.api.security.ISecuredBlock secured
                && new com.ashley.cplots.compat.EconomyPlots().checkAccess(owner, level, pos, secured,
                        com.ashley.ceconomy.api.security.SecurityAction.BREAK) == com.ashley.ceconomy.api.security.SecurityDecision.DENY);
        // Non-living targets never reach LivingIncomingDamageEvent, including item frames and vehicles.
        // Ownerless blasts are judged as an anonymous actor, exactly like their block damage above.
        event.getAffectedEntities().removeIf(entity -> !(entity instanceof net.minecraft.world.entity.LivingEntity)
                && RegionHelper.handleEventCancellation(event, level, owner, new Location(entity), 3));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkPiston(net.neoforged.neoforge.event.level.PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return;
        boolean extend = event.getPistonMoveType().isExtend;
        var head = event.getFaceOffsetPos();
        var base = event.getPos();
        // A piston inside a typed plot was placed by someone with build rights there; it may move blocks within that plot.
        java.util.function.Predicate<BlockPos> ownPlot = pos -> com.ashley.cplots.api.util.helper.PlotFluidRules.sameTypedPlot(level, base, pos);
        if (!ownPlot.test(head) && RegionHelper.handleEventCancellation(event, level, null, new Location(level, head), extend ? 1 : 0)) {
            event.setCanceled(true); return;
        }
        // A normal retracting piston removes its head without pulling the block two cells away.
        if (!extend && event.getState().getBlock() instanceof com.ashley.cplots.mixin.PistonBaseBlockAccessor piston && !piston.cplots$isSticky()) return;
        var resolver = event.getStructureHelper();
        if (!extend && resolver != null) ((com.ashley.cplots.api.util.helper.PistonResolverPreview)resolver).cplots$previewRetraction();
        if (resolver == null || !resolver.resolve()) return; // Vanilla will reject an impossible movement.
        Direction movement = extend ? event.getDirection() : event.getDirection().getOpposite();
        for (var pos : resolver.getToPush()) {
            if (ownPlot.test(pos) && ownPlot.test(pos.relative(movement))) continue;
            if (RegionHelper.handleEventCancellation(event, level, null, new Location(level,pos), 0)
                    || RegionHelper.handleEventCancellation(event, level, null, new Location(level,pos.relative(movement)), 1)) {
                event.setCanceled(true); return;
            }
        }
        for (var pos : resolver.getToDestroy()) if (!ownPlot.test(pos) && RegionHelper.handleEventCancellation(event, level, null, new Location(level,pos), 0)) {
            event.setCanceled(true); return;
        }
    }

    /** Pets act for their owner. Returns the player behind an attack, or null for nobody/another mob. */
    private static Player attackingPlayer(Entity entity) {
        if (entity instanceof Player player) return player;
        return entity instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwner() instanceof Player owner ? owner : null;
    }

    /** Whether the attacker (null = anonymous: redstone TNT, dispensers) may not harm the target here. */
    private static boolean deniesHarm(Event event, Player attacker, Entity target) {
        if (target instanceof Player victim) {
            if (attacker == null) return RegionHelper.resolveRule(new Location(victim), victim, 5) != RegionRuleSet.RuleOverrideType.ALLOW;
            return attacker != victim && !RegionHelper.allowsPvp(attacker, victim); // Your own TNT/arrows still hurt you.
        }
        return RegionHelper.handleEventCancellation(event, target.level(), attacker, new Location(target), 3);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        var target = event.getEntity();
        if (target.level().isClientSide) return;
        var source = event.getSource();
        Player attacker = attackingPlayer(source.getEntity());
        if (source.getEntity() == null) {
            // Nobody owns redstone/dispenser TNT, ownerless projectiles or potion clouds.
            // Treat them as an anonymous attacker: players are only exposed where PvP is allowed.
            var direct = source.getDirectEntity();
            boolean anonymousAttack = source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)
                    || direct instanceof net.minecraft.world.entity.projectile.Projectile
                    || direct instanceof net.minecraft.world.entity.item.PrimedTnt
                    || direct instanceof net.minecraft.world.entity.AreaEffectCloud;
            if (anonymousAttack && deniesHarm(event, null, target)) event.setCanceled(true);
            return;
        }
        if (attacker == null) return; // Hostile mobs and other non-player attackers keep vanilla behaviour.
        if (deniesHarm(event, attacker, target)) {
            event.setCanceled(true);
            if (source.getEntity() == attacker) sendErrorMessage(attacker);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkExplosionKnockback(net.neoforged.neoforge.event.level.ExplosionKnockbackEvent event) {
        // Cancelled damage still launches the victim (e.g. a wind charge off a ledge); deny the push too.
        if (event.getLevel().isClientSide) return;
        Entity cause = event.getExplosion().getIndirectSourceEntity();
        Player attacker = attackingPlayer(cause);
        if (cause != null && attacker == null) return; // Mob-caused blasts keep vanilla behaviour.
        if (deniesHarm(event, attacker, event.getAffectedEntity())) event.setKnockbackVelocity(net.minecraft.world.phys.Vec3.ZERO);
    }

    //-----------------------------------------------------------------------------------------------------------------------------------------------\\

    //RULE 0: BLOCK BREAKING CHECKS

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkBlockBreak(BlockEvent.BreakEvent event) {
        Level level = (Level) event.getLevel();
        Location location = new Location(level, event.getPos());
        Player player = event.getPlayer();
        var control=level.getBlockState(event.getPos());
        if ((control.is(com.ashley.cplots.registry.BlockRegistry.REGION_PROTECTOR.get())
                || control.is(com.ashley.cplots.registry.BlockRegistry.RENT_ACCEPTOR.get())
                || control.is(com.ashley.cplots.registry.BlockRegistry.MINE_GENERATOR.get()))
                && !com.ashley.cplots.packet.PacketAccess.isAdministrator(player)) { event.setCanceled(true); sendErrorMessage(player); return; }

        if (level.getBlockEntity(event.getPos()) instanceof com.ashley.ceconomy.api.security.ISecuredBlock secured
                && new com.ashley.cplots.compat.EconomyPlots().checkAccess(player,level,event.getPos(),secured,com.ashley.ceconomy.api.security.SecurityAction.BREAK)
                == com.ashley.ceconomy.api.security.SecurityDecision.DENY) { event.setCanceled(true); sendErrorMessage(player); return; }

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
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
                || !(event.getEntity() instanceof Player player)
                || com.ashley.cplots.packet.PacketAccess.isAdministrator(player)) return;

        // Multi-place events contain the original state of every changed position.
        // The world already contains the tentative placement; NeoForge rolls it all back on cancellation.
        var snapshots = event instanceof BlockEvent.EntityMultiPlaceEvent multi
                ? multi.getReplacedBlockSnapshots() : java.util.List.of(event.getBlockSnapshot());
        var positions = snapshots.stream().map(net.neoforged.neoforge.common.util.BlockSnapshot::getPos).distinct().toList();
        boolean deployer = com.ashley.cplots.api.util.helper.PlotDeployerRules.isDeployer(player);
        var placements = new java.util.IdentityHashMap<RegionProfile, java.util.Set<Block>>();

        // Preflight the complete placement before counting blocks or emitting success messages.
        for (BlockPos pos : positions) {
            Location location = new Location(level, pos);
            RegionProfile profile = RegionHelper.getPrioritizedRegionProfile(location, 1);
            if (deployer) {
                // Deployers are judged by the deployer rules, but still obey trading-post and block limits below.
                if (!com.ashley.cplots.api.util.helper.PlotDeployerRules.allows(player, location, 1)) { event.setCanceled(true); return; }
            } else if (RegionHelper.handleEventCancellation(event, level, player, location, 1)) {
                event.setCanceled(true); sendErrorMessage(player); return;
            }
            Block block = level.getBlockState(pos).getBlock();
            if (profile != null && profile.getType() == RegionProfile.Type.RESIDENTIAL && block instanceof TradingPostBlock) {
                event.setCanceled(true);
                sendErrorMessage(player, "You cannot place a Trading Post in a residential plot!");
                return;
            }
            if (profile != null) placements.computeIfAbsent(profile, ignored -> new java.util.HashSet<>()).add(block);
        }

        // Count a given block/plot pair only once for the entire placement.
        var warnings = new java.util.ArrayList<String>();
        for (var placement : placements.entrySet()) for (Block block : placement.getValue()) {
            RegionProfile profile = placement.getKey();
            var limitEntry = PlotBlockPlaceLimitFile.getEntry(block);
            if (limitEntry == null) continue;
            try {
                AABB region = profile.getRegion();
                long limit = limitEntry.getLimit(PlotBlockCounter.volume(region));
                long count = PlotBlockCounter.count(level, region, block, limit);
                if (count > limit) {
                    event.setCanceled(true);
                    sendErrorMessage(player, block.getName().getString() + " Limit Reached: maximum " + limit);
                    return;
                }
                warnings.add(block.getName().getString() + " Limit: " + count + " / " + limit);
            } catch (ArithmeticException overflow) {
                event.setCanceled(true); sendErrorMessage(player, "Plot volume is too large to verify placement limits."); return;
            } catch (IllegalArgumentException unavailable) {
                event.setCanceled(true); sendErrorMessage(player, unavailable.getMessage()); return;
            }
        }
        for (String warning : warnings) sendWarnMessage(player, warning);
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

        // Trading is public; CEconomy's CONFIGURE checks still protect stock and settings.
        if (location.getBlockEntity() instanceof TradingPostBlockEntity) return;

        if (level.getBlockEntity(event.getPos()) instanceof com.ashley.ceconomy.api.security.ISecuredBlock secured
                && new com.ashley.cplots.compat.EconomyPlots().checkAccess(player,level,event.getPos(),secured,com.ashley.ceconomy.api.security.SecurityAction.USE)
                == com.ashley.ceconomy.api.security.SecurityDecision.DENY) { event.setCanceled(true); event.setCancellationResult(InteractionResult.FAIL); sendErrorMessage(player); return; }

        // BACKPACK CONDITION (Only if Sophisticated Backpacks is installed)
        if (CPlots.isModLoaded("sophisticatedbackpacks")) {
            if (com.ashley.cplots.api.util.helper.ModCompat.isInstance(location.getBlock(), "net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlock") && player.isShiftKeyDown()) {
                // CHECK BLOCK BREAK
                if (RegionHelper.handleEventCancellation(event, level, player, location, 0)) {
                    event.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
                    event.setUseItem(net.neoforged.neoforge.common.util.TriState.FALSE);
                    event.setCanceled(true);
                    sendErrorMessage(player);
                }
                return;
            }
        }

        // DEPLOYER CONDITION (Only if Create is installed)
        if (CPlots.isModLoaded("create")) {
            if (com.ashley.cplots.api.util.helper.PlotDeployerRules.isDeployer(player)) {
                if (!com.ashley.cplots.api.util.helper.PlotDeployerRules.allows(player, location, 2)) {
                    event.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
                    event.setUseItem(net.neoforged.neoforge.common.util.TriState.FALSE);
                    event.setCanceled(true);
                    sendErrorMessage(player);
                }
                return;
            }

            // CREATE WRENCH CONDITION
            if (com.ashley.cplots.api.util.helper.ModCompat.isInstance(mainHand.getItem(), "com.simibubi.create.content.equipment.wrench.WrenchItem") && player.isCrouching()) {
                // CHECK BLOCK BREAK
                if (RegionHelper.handleEventCancellation(event, level, player, location, 0)) {
                    event.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
                    event.setUseItem(net.neoforged.neoforge.common.util.TriState.FALSE);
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

        // Items that put an entity into the cell in front of the clicked face must be allowed to place there too.
        var held = player.getItemInHand(event.getHand()).getItem();
        if (event.getFace() != null && (held instanceof net.minecraft.world.item.SpawnEggItem || held instanceof net.minecraft.world.item.ArmorStandItem
                || held instanceof net.minecraft.world.item.MinecartItem || held instanceof net.minecraft.world.item.EndCrystalItem)
                && RegionHelper.handleEventCancellation(event, level, player, new Location(level, event.getPos().relative(event.getFace())), 1)) {
            event.setUseItem(net.neoforged.neoforge.common.util.TriState.FALSE);
            if (RegionHelper.handleEventCancellation(event, level, player, location, 2)) {
                event.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
                event.setCanceled(true);
            }
            sendErrorMessage(player);
            return;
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
            // Secondary use is Shift, not the crouching pose forced by a low ceiling.
            if (!(player.getItemInHand(event.getHand()).getItem() instanceof BlockItem) || !player.isSecondaryUseActive()) {
                if (RegionHelper.handleEventCancellation(event, level, player, location, 2)) {
                    event.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
                    event.setUseItem(net.neoforged.neoforge.common.util.TriState.FALSE);
                    event.setCanceled(true);
                    sendErrorMessage(player, "Couldn't place! Try crouching.");
                }
            } else if (RegionHelper.handleEventCancellation(event, level, player, location, 2)) {
                // Only the placement path is allowed. Also handles items that bypass vanilla sneak-use.
                event.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
            }
        } else {
            // Interaction is denied if no adjacent block allows it
            if (RegionHelper.handleEventCancellation(event, level, player, location, 2)) {
                event.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
                event.setUseItem(net.neoforged.neoforge.common.util.TriState.FALSE);
                event.setCanceled(true);
                sendErrorMessage(player);
            }
        }
    }



    //RULE 3: ENTITY HURTING CHECKS

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkEntityHurt(AttackEntityEvent event) {

        Entity damager = event.getEntity();
        Entity target = event.getTarget();

        // Use getCommandSenderWorld() to retrieve the level
        Level level = damager.getCommandSenderWorld();
        Location location = new Location(target);

        // Check if the target is from the Car mod
        if (CPlots.isModLoaded("car") && com.ashley.cplots.api.util.helper.ModCompat.isInstance(target, "de.maxhenkel.car.entity.car.base.EntityCarBase")) {
            return;
        }

        // Check if the target is from the SimplePlanes mod
        if (CPlots.isModLoaded("simpleplanes") && com.ashley.cplots.api.util.helper.ModCompat.isInstance(target, "xyz.przemyk.simpleplanes.entities.PlaneEntity")) {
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
    public void checkProjectileBlockHit(ProjectileImpactEvent event) {
        var projectile = event.getProjectile();
        if (projectile.level().isClientSide || !(event.getRayTraceResult() instanceof net.minecraft.world.phys.BlockHitResult hit)) return;
        Player actor = projectile.getOwner() instanceof Player player ? player : null;
        if (actor == null && projectile.getOwner() != null) return; // Mob projectiles keep vanilla behaviour.
        if (actor != null && com.ashley.cplots.packet.PacketAccess.isAdministrator(actor)) return;
        Level level = projectile.level();
        BlockPos pos = hit.getBlockPos();
        Block block = level.getBlockState(pos).getBlock();
        boolean denied;
        if (projectile instanceof net.minecraft.world.entity.projectile.SmallFireball) {
            // Fire charges place fire in front of the face they hit.
            BlockPos fire = pos.relative(hit.getDirection());
            denied = actor == null ? !com.ashley.cplots.api.util.helper.PlotEnvironmentRules.allows(level, fire, 1)
                    : RegionHelper.handleEventCancellation(event, level, actor, new Location(level, fire), 1);
        } else if (block instanceof net.minecraft.world.level.block.DecoratedPotBlock || block instanceof net.minecraft.world.level.block.ChorusFlowerBlock
                || block instanceof net.minecraft.world.level.block.PointedDripstoneBlock || block instanceof net.minecraft.world.level.block.TntBlock) {
            denied = RegionHelper.handleEventCancellation(event, level, actor, new Location(level, pos), 0);
        } else if (block instanceof net.minecraft.world.level.block.AbstractCandleBlock || block instanceof net.minecraft.world.level.block.CampfireBlock
                || block instanceof net.minecraft.world.level.block.ButtonBlock || block instanceof net.minecraft.world.level.block.BellBlock
                || block instanceof net.minecraft.world.level.block.LightningRodBlock) {
            denied = RegionHelper.handleEventCancellation(event, level, actor, new Location(level, pos), 2);
        } else return;
        if (!denied) return;
        event.setCanceled(true);
        // A cancelled hit would otherwise keep flying into the block; return arrows and tridents as items.
        if (projectile instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow
                && arrow.pickup == net.minecraft.world.entity.projectile.AbstractArrow.Pickup.ALLOWED)
            arrow.spawnAtLocation(arrow.getPickupItemStackOrigin().copy());
        projectile.discard();
        if (actor != null) sendErrorMessage(actor);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkNonPlayerProjectileImpact(ProjectileImpactEvent event) {
        // Non-living targets never reach LivingIncomingDamageEvent; guard every projectile type here.
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || hit.getEntity() instanceof Player) return;
        var owner = event.getProjectile().getOwner();
        if (owner instanceof Player player) {
            if (RegionHelper.handleEventCancellation(event, hit.getEntity().level(), player, new Location(hit.getEntity()), 3)) {
                sendErrorMessage(player);
                event.setCanceled(true);
            }
        } else if (owner == null && !(hit.getEntity() instanceof net.minecraft.world.entity.LivingEntity)
                // Dispensed arrows and other ownerless shots: frames, paintings and vehicles are judged anonymously.
                && RegionHelper.handleEventCancellation(event, hit.getEntity().level(), null, new Location(hit.getEntity()), 3)) {
            event.setCanceled(true);
        }
    }



    //-----------------------------------------------------------------------------------------------------------------------------------------------\\

    //RULE 4: ENTITY INTERACTING CHECKS

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkEntityInteract(PlayerInteractEvent.EntityInteract event) {

        if (isPublicNpc(event.getTarget())) return;

        // Retrieve the level (world) and player from the event
        Level level = event.getLevel(); // Updated for Forge 1.20.1
        Location location = new Location(level, event.getPos());
        Player player = event.getEntity();

        // Check if the target is from the Car mod
        if (CPlots.isModLoaded("car") && com.ashley.cplots.api.util.helper.ModCompat.isInstance(event.getTarget(), "de.maxhenkel.car.entity.car.base.EntityCarBase")) {
            return;
        }

        // Check if the target is from the SimplePlanes mod
        if (CPlots.isModLoaded("simpleplanes") && com.ashley.cplots.api.util.helper.ModCompat.isInstance(event.getTarget(), "xyz.przemyk.simpleplanes.entities.PlaneEntity")) {
            return;
        }

        // Check if the target is from the Corpse mod
        if (CPlots.isModLoaded("corpse") && event.getTarget() instanceof CorpseEntity) {
            return;
        }

        // Deployer condition (Only if Create mod is installed)
        if (com.ashley.cplots.api.util.helper.PlotDeployerRules.isDeployer(player)) {
            if (!com.ashley.cplots.api.util.helper.PlotDeployerRules.allows(player, location, 4)) event.setCanceled(true);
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

        if (isPublicNpc(event.getTarget())) return;

        // Retrieve the level (world) and player from the event
        Level level = event.getLevel(); // Updated for Forge 1.20.1
        Location location = new Location(level, event.getPos());
        Player player = event.getEntity();

        // Check if the target is from the Car mod
        if (CPlots.isModLoaded("car") && com.ashley.cplots.api.util.helper.ModCompat.isInstance(event.getTarget(), "de.maxhenkel.car.entity.car.base.EntityCarBase")) {
            return;
        }

        // Check if the target is from the SimplePlanes mod
        if (CPlots.isModLoaded("simpleplanes") && com.ashley.cplots.api.util.helper.ModCompat.isInstance(event.getTarget(), "xyz.przemyk.simpleplanes.entities.PlaneEntity")) {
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

    private static boolean isPublicNpc(Entity target) {
        return com.ashley.cplots.api.util.helper.ModCompat.isInstance(target, "noppes.npcs.entity.EntityNPCInterface");
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkPVP(AttackEntityEvent event) {
        if (event.getTarget() instanceof Player && event.getEntity() instanceof Player player && !RegionHelper.allowsPvp(player, event.getTarget())) {
            event.setCanceled(true); sendErrorMessage(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkProjectileImpact(ProjectileImpactEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile projectile
                && projectile.getOwner() instanceof Player shooter
                && event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof Player
                && !RegionHelper.allowsPvp(shooter, hit.getEntity())) event.setCanceled(true);
    }

    //-----------------------------------------------------------------------------------------------------------------------------------------------\\

    //MISC CHECKS

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void checkSetSpawn(PlayerSetSpawnEvent event) {

        Player player = event.getEntity(); // Use getEntity() to get the player
        if (player.level().isClientSide) return;
        Level level = player.getServer().getLevel(event.getSpawnLevel());
        if (level == null) return;
        BlockPos spawnPos = event.getNewSpawn();

        // If the spawn position is null, exit early
        if (spawnPos == null) {
            return;
        }

        Location location = new Location(level, spawnPos);

        RegionProfile profile = RegionHelper.getPrioritizedRegionProfile(location, 2);

        // Allow creative players to bypass this restriction
        if (com.ashley.cplots.packet.PacketAccess.isAdministrator(player)) {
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
