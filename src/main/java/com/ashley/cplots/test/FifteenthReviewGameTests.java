package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionRuleSet.RuleOverrideType;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.persistence.PersistentPlots;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.team.RegionTeam;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.*;
import java.nio.file.Files;
import java.util.*;

@GameTestHolder("cplots_fifteenth_review") @PrefixGameTestTemplate(false)
public final class FifteenthReviewGameTests {
    private static final String TEMPLATE="cplots_fifteenth_review";
    private static void fireTicks(ServerLevel level,BlockPos fire,int count) {
        var random=RandomSource.create(123456);
        for (int i=0;i<count;i++) {
            level.setBlockAndUpdate(fire,Blocks.FIRE.defaultBlockState());
            level.getBlockState(fire).tick(level,fire,random);
        }
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void fireRespectsBreakingAndPlacementAndAllowsBurning(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3)); var fire=pos.west();
        var rule=level.getGameRules().getRule(GameRules.RULE_DOFIRETICK); boolean old=rule.get(); rule.set(true,level.getServer());
        level.setBlockAndUpdate(pos,Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(fire.below(),Blocks.NETHERRACK.defaultBlockState());
        var p=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,1,1));
        try {
            p.getRuleSet().ruleSets[1]=RuleOverrideType.ALLOW;
            fireTicks(level,fire,1000); h.assertTrue(level.getBlockState(pos).is(Blocks.OAK_PLANKS),"Breaking PREVENT allowed fire damage");
            p.getRuleSet().ruleSets[0]=RuleOverrideType.ALLOW; p.getRuleSet().ruleSets[1]=RuleOverrideType.PREVENT;
            fireTicks(level,fire,1000); h.assertTrue(level.getBlockState(pos).is(Blocks.OAK_PLANKS),"Placement PREVENT allowed burning/ignition");
            p.getRuleSet().ruleSets[1]=RuleOverrideType.ALLOW;
            fireTicks(level,fire,1000); h.assertFalse(level.getBlockState(pos).is(Blocks.OAK_PLANKS),"Allowed fire no longer burns wood");
        } finally { PublicInteractionGameTests.remove(p); rule.set(old,level.getServer()); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void fireCannotSpreadIntoProtectedAir(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3)); var fire=pos.west();
        var rule=level.getGameRules().getRule(GameRules.RULE_DOFIRETICK); boolean old=rule.get(); rule.set(true,level.getServer());
        level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos.east(),Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(pos.below(),Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(fire.below(),Blocks.NETHERRACK.defaultBlockState());
        var p=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,1,1));
        try {
            fireTicks(level,fire,1000); h.assertTrue(level.getBlockState(pos).isAir(),"Fire spread into protected air");
            p.getRuleSet().ruleSets[1]=RuleOverrideType.ALLOW;
            fireTicks(level,fire,1000); h.assertTrue(level.getBlockState(pos).is(Blocks.FIRE),"Allowed spread failed");
            // A higher-priority global denial must also apply to natural changes.
            var global=PublicInteractionGameTests.profile(h,pos.above(5),new BlockPos(1,1,1)); global.setGlobal(true);
            try {
                p.setPriority(1); level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
                fireTicks(level,fire,1000); h.assertTrue(level.getBlockState(pos).isAir(),"Global fire protection was ignored");
            } finally { PublicInteractionGameTests.remove(global); }
        } finally { PublicInteractionGameTests.remove(p); rule.set(old,level.getServer()); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void lavaCannotIgniteProtectedAir(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(5,3,5));
        var rule=level.getGameRules().getRule(GameRules.RULE_DOFIRETICK); boolean old=rule.get(); rule.set(true,level.getServer());
        for(var cell:BlockPos.betweenClosed(pos.offset(-4,0,-4),pos.offset(4,0,4))) level.setBlock(cell,Blocks.OAK_PLANKS.defaultBlockState(),2);
        for(var cell:BlockPos.betweenClosed(pos.offset(-4,1,-4),pos.offset(4,4,4))) level.setBlock(cell,Blocks.AIR.defaultBlockState(),2);
        level.setBlock(pos,Blocks.LAVA.defaultBlockState(),2);
        var p=PublicInteractionGameTests.profile(h,pos.offset(-4,1,-4),new BlockPos(9,4,9));
        try {
            var random=RandomSource.create(2468);
            for(int i=0;i<500;i++) Fluids.LAVA.defaultFluidState().randomTick(level,pos,random);
            h.assertFalse(hasFire(level,pos),"Lava ignited protected air");
            p.getRuleSet().ruleSets[1]=RuleOverrideType.OFF;
            for(int i=0;i<500 && !hasFire(level,pos);i++) Fluids.LAVA.defaultFluidState().randomTick(level,pos,random);
            h.assertTrue(hasFire(level,pos),"Unrestricted lava ignition failed");
        } finally { PublicInteractionGameTests.remove(p); rule.set(old,level.getServer()); }
        h.succeed();
    }
    private static boolean hasFire(ServerLevel level,BlockPos pos) {
        for(var cell:BlockPos.betweenClosed(pos.offset(-4,1,-4),pos.offset(4,4,4))) if(level.getBlockState(cell).is(Blocks.FIRE)) return true;
        return false;
    }
    private static Goal goal(EnderMan mob,String name) throws Exception {
        var type=Class.forName("net.minecraft.world.entity.monster.EnderMan$"+name);
        var ctor=type.getDeclaredConstructor(EnderMan.class); ctor.setAccessible(true); return (Goal)ctor.newInstance(mob);
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void endermanCannotTakeProtectedBlocksOrDuplicateThem(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3));
        level.setBlockAndUpdate(pos,Blocks.DIRT.defaultBlockState());
        var mob=EntityType.ENDERMAN.create(level); mob.setPos(pos.getX()+1.5,pos.getY(),pos.getZ()+0.5); mob.getRandom().setSeed(123);
        var p=PublicInteractionGameTests.profile(h,pos,new BlockPos(1,1,1));
        try {
            var goal=goal(mob,"EndermanTakeBlockGoal");
            for(int i=0;i<5000;i++) goal.tick();
            h.assertTrue(mob.getCarriedBlock()==null && level.getBlockState(pos).is(Blocks.DIRT),"Protected dirt was stolen or duplicated");
            p.getRuleSet().ruleSets[0]=RuleOverrideType.ALLOW;
            for(int i=0;i<5000 && mob.getCarriedBlock()==null;i++) goal.tick();
            h.assertTrue(mob.getCarriedBlock()!=null && level.getBlockState(pos).isAir(),"Allowed Enderman theft failed");
        } finally { PublicInteractionGameTests.remove(p); mob.discard(); }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void endermanChecksPlacementDestinationAndKeepsCarriedBlock(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(3,3,3));
        for(var cell:BlockPos.betweenClosed(pos.offset(-1,-1,-1),pos.offset(1,-1,1))) level.setBlock(cell,Blocks.STONE.defaultBlockState(),2);
        for(var cell:BlockPos.betweenClosed(pos.offset(-1,0,-1),pos.offset(1,1,1))) level.setBlock(cell,Blocks.AIR.defaultBlockState(),2);
        var mob=EntityType.ENDERMAN.create(level); mob.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+0.5);
        mob.setCarriedBlock(Blocks.DIRT.defaultBlockState()); mob.getRandom().setSeed(321);
        // Supports are deliberately outside the protected region: only the actual destination is denied.
        var p=PublicInteractionGameTests.profile(h,pos.offset(-1,0,-1),new BlockPos(3,2,3));
        try {
            var goal=goal(mob,"EndermanLeaveBlockGoal");
            for(int i=0;i<1000;i++) goal.tick();
            h.assertTrue(mob.getCarriedBlock()!=null,"Denied placement consumed the carried block");
            for(var cell:BlockPos.betweenClosed(pos.offset(-1,0,-1),pos.offset(1,1,1))) h.assertTrue(level.getBlockState(cell).isAir(),"Enderman placed inside protected destination");
            p.getRuleSet().ruleSets[1]=RuleOverrideType.ALLOW;
            for(int i=0;i<1000 && mob.getCarriedBlock()!=null;i++) goal.tick();
            h.assertTrue(mob.getCarriedBlock()==null,"Allowed Enderman placement failed");
        } finally { PublicInteractionGameTests.remove(p); mob.discard(); }
        h.succeed();
    }
    public static final class RejectReplacement {
        final ServerLevel level; final UUID original; boolean throwFailure;
        RejectReplacement(ServerLevel level,UUID original) { this.level=level; this.original=original; }
        @SubscribeEvent public void join(EntityJoinLevelEvent event) {
            if(event.getLevel()==level && event.getEntity().getType()==EntityType.CHICKEN && !event.getEntity().getUUID().equals(original)) {
                if(throwFailure) throw new IllegalStateException("Expected reset callback failure");
                event.setCanceled(true);
            }
        }
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void failedResetRestoresBlocksInventoryEntitiesAndTenant(GameTestHelper h) throws Exception {
        try(var f=new EleventhReviewGameTests.Fixture(h.getLevel(),h.absolutePos(new BlockPos(1,2,1)))) {
            var rentPos=f.block.getBlockPos().north(); f.level.setBlockAndUpdate(rentPos,BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
            var rent=(RentAcceptorBlockEntity)f.level.getBlockEntity(rentPos); rent.onLoad(); f.block.checkForRentAcceptors();
            var team=RegionTeam.create("rollback_"+UUID.randomUUID(),h.makeMockPlayer(GameType.SURVIVAL),null);
            try {
                rent.rentType="Residential"; rent.refillRentTime(); rent.setResidentTeam(team);
                var tenancy=PersistentPlots.tenant(f.block.profile).tenancyId;
                var chestPos=f.start.offset(1,0,1); f.level.setBlockAndUpdate(chestPos,Blocks.CHEST.defaultBlockState());
                ((ChestBlockEntity)f.level.getBlockEntity(chestPos)).setItem(0,new ItemStack(Items.EMERALD,3));
                var chicken=f.add(EntityType.CHICKEN.create(f.level),2.5,2.5);
                h.assertTrue(f.block.savePlot(),"Could not save rollback fixture");
                ((ChestBlockEntity)f.level.getBlockEntity(chestPos)).setItem(0,new ItemStack(Items.DIAMOND,17));
                f.level.setBlockAndUpdate(f.start,Blocks.GOLD_BLOCK.defaultBlockState());
                var blocker=new RejectReplacement(f.level,chicken.getUUID()); NeoForge.EVENT_BUS.register(blocker);
                try {
                    for(boolean throwing:new boolean[]{false,true}) {
                        blocker.throwFailure=throwing;
                        h.assertFalse(f.block.loadPlot(f.level),"Rejected/throwing spawn reported reset success");
                        h.assertTrue(f.level.getBlockState(f.start).is(Blocks.GOLD_BLOCK),"Failure did not roll back block changes");
                        var chest=(ChestBlockEntity)f.level.getBlockEntity(chestPos);
                        h.assertTrue(chest.getItem(0).is(Items.DIAMOND) && chest.getItem(0).getCount()==17,"Rollback lost live inventory");
                        h.assertTrue(chicken.isAlive() && f.entities().size()==1,"Failure changed original entities or left replacements");
                        h.assertTrue(team.getId().equals(rent.residentTeamID) && tenancy.equals(PersistentPlots.tenant(f.block.profile).tenancyId),"Failure ended tenancy");
                        h.assertFalse(Files.exists(PlotResetRecovery.file(f.level,f.block.getBlockPos())),"Completed rollback retained pending journal");
                    }
                } finally { NeoForge.EVENT_BUS.unregister(blocker); }
                h.assertTrue(f.block.loadPlot(f.level),"Successful reset failed after removing blocker");
                h.assertTrue(((ChestBlockEntity)f.level.getBlockEntity(chestPos)).getItem(0).is(Items.EMERALD),"Successful reset did not restore saved inventory");
                h.assertTrue(chicken.isRemoved() && rent.residentTeamID==null,"Successful reset did not commit entities/tenancy");
            } finally { team.delete(); }
        }
        h.succeed();
    }
    @GameTest(templateNamespace=TEMPLATE,template="test_empty")
    public static void pendingBackupSurvivesReopenAndOperatorRecovery(GameTestHelper h) throws Exception {
        try(var f=new EleventhReviewGameTests.Fixture(h.getLevel(),h.absolutePos(new BlockPos(1,2,1)))) {
            var chestPos=f.start.offset(1,0,1); f.level.setBlockAndUpdate(chestPos,Blocks.CHEST.defaultBlockState());
            var chest=(ChestBlockEntity)f.level.getBlockEntity(chestPos); chest.setItem(0,new ItemStack(Items.DIAMOND,23));
            h.assertTrue(f.block.savePlot(),"Could not save recovery fixture");
            PlotResetRecovery.capture(f.level,f.block.getBlockPos(),f.start,new BlockPos(6,6,6));
            chest.setItem(0,new ItemStack(Items.DIRT,1)); f.level.setBlockAndUpdate(f.start,Blocks.GOLD_BLOCK.defaultBlockState());
            h.assertFalse(f.block.loadPlot(f.level),"Pending recovery was overwritten by a new reset");
            h.assertTrue(f.level.getBlockState(f.start).is(Blocks.GOLD_BLOCK),"Pending backup refusal modified the plot");
            var originalOffset=f.block.profile.getOffset(); f.block.profile.setOffset(new Location(f.level,3,0,0));
            h.assertFalse(f.block.recoverPlot(f.level),"Mismatched recovery geometry was accepted");
            h.assertTrue(Files.exists(PlotResetRecovery.file(f.level,f.block.getBlockPos())),"Failed recovery removed backup");
            f.block.profile.setOffset(originalOffset);
            var pos=f.block.getBlockPos(); String command="cplots plots recover "+f.level.dimension().location()+" "+pos.getX()+" "+pos.getY()+" "+pos.getZ();
            int result=f.level.getServer().getCommands().getDispatcher().execute(command,f.level.getServer().createCommandSourceStack());
            h.assertTrue(result==1,"Operator recovery command failed");
            chest=(ChestBlockEntity)f.level.getBlockEntity(chestPos);
            h.assertTrue(chest.getItem(0).is(Items.DIAMOND) && chest.getItem(0).getCount()==23,"Reopened backup lost inventory");
            h.assertTrue(f.level.getBlockState(f.start).isAir(),"Reopened backup did not restore blocks");
            h.assertFalse(Files.exists(PlotResetRecovery.file(f.level,pos)),"Successful recovery retained backup");
            var framePos=f.start.offset(1,1,2);
            var originalFrame=new net.minecraft.world.entity.decoration.ItemFrame(f.level,framePos,Direction.NORTH);
            var mapItem=MapItem.create(f.level,framePos.getX(),framePos.getZ(),(byte)0,true,false);
            originalFrame.setItem(mapItem); f.level.addFreshEntity(originalFrame);
            var map=MapItem.getSavedData(originalFrame.getItem(),f.level);
            map.tickCarriedBy(h.makeMockPlayer(GameType.SURVIVAL),originalFrame.getItem());
            var replacementFrame=new net.minecraft.world.entity.decoration.ItemFrame(f.level,framePos,Direction.NORTH);
            replacementFrame.setItem(mapItem.copy());
            PlotSnapshotEntities.discardReplacements(f.level,List.of(replacementFrame));
            h.assertValueEqual(map.save(new net.minecraft.nbt.CompoundTag(),f.level.registryAccess()).getList("frames",net.minecraft.nbt.Tag.TAG_COMPOUND).size(),1,"Unspawned replacement removed the original map marker");
        }
        h.succeed();
    }
}
