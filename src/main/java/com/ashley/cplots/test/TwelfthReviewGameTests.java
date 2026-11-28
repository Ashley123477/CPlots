package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.*;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.config.CPlotsConfig;
import com.ashley.cplots.file.*;
import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.mixin.*;
import com.ashley.cplots.persistence.PersistentPlots;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;
import java.nio.file.*;
import java.util.*;

@GameTestHolder("cplots_twelfth_review") @PrefixGameTestTemplate(false)
public final class TwelfthReviewGameTests {
    private static ServerPlayer player(ServerLevel level, BlockPos target, GameType mode) {
        var actor = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "twelfth_actor"), ClientInformation.createDefault()) {
            @Override public boolean hasPermissions(int permission) { return permission <= 2; }
        };
        new ServerGamePacketListenerImpl(actor.server, new Connection(PacketFlow.SERVERBOUND), actor, CommonListenerCookie.createInitial(actor.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) { }
            @Override public void send(Packet<?> packet, PacketSendListener listener) { }
        };
        actor.gameMode.changeGameModeForPlayer(mode);
        actor.setPos(target.getX()+.5, target.getY()+2, target.getZ()+.5); actor.setXRot(90); actor.setYRot(0);
        return actor;
    }
    private static RegionProfile region(ServerLevel level, BlockPos start, BlockPos size) {
        var profile = new RegionProfile(level, new Location(level, start));
        profile.setOffset(new Location(level, 0, 0, 0)); profile.setSize(new Location(level, size)); profile.setPriority(Integer.MAX_VALUE);
        RegionHelper.allProfiles.put(new RegionHelper.RegionKey(level.dimension(), start), profile); return profile;
    }
    private static void remove(RegionProfile profile) {
        RegionHelper.allProfiles.values().removeIf(value -> value == profile);
    }
    private static void bucket(ServerPlayer actor, Item item) {
        actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        actor.gameMode.useItem(actor, actor.level(), actor.getMainHandItem(), InteractionHand.MAIN_HAND);
    }
    @GameTest(templateNamespace="cplots_twelfth_review", template="test_empty")
    public static void bucketsRespectPlacementBreakingAndWaterloggedDestination(GameTestHelper h) {
        var level=h.getLevel(); var floor=h.absolutePos(new BlockPos(2,2,2)); var target=floor.above();
        var profile=region(level,target,new BlockPos(1,2,1));
        var actor=player(level,floor,GameType.SURVIVAL);
        level.setBlockAndUpdate(floor,Blocks.STONE.defaultBlockState()); level.setBlockAndUpdate(target,Blocks.AIR.defaultBlockState());
        profile.getRuleSet().ruleSets[2]=RegionRuleSet.RuleOverrideType.ALLOW;
        try {
            profile.getRuleSet().ruleSets[1]=RegionRuleSet.RuleOverrideType.PREVENT;
            bucket(actor,Items.WATER_BUCKET);
            h.assertTrue(level.getFluidState(target).isEmpty() && actor.getMainHandItem().is(Items.WATER_BUCKET),"Denied placement flooded plot/consumed bucket");
            profile.getRuleSet().ruleSets[1]=RegionRuleSet.RuleOverrideType.ALLOW;
            bucket(actor,Items.WATER_BUCKET);
            h.assertTrue(level.getFluidState(target).isSource() && actor.getMainHandItem().is(Items.BUCKET),"Allowed placement stopped working");
            profile.getRuleSet().ruleSets[0]=RegionRuleSet.RuleOverrideType.PREVENT;
            bucket(actor,Items.BUCKET);
            h.assertTrue(level.getFluidState(target).isSource() && actor.getMainHandItem().is(Items.BUCKET),"Denied pickup drained source");
            profile.getRuleSet().ruleSets[0]=RegionRuleSet.RuleOverrideType.ALLOW;
            bucket(actor,Items.BUCKET);
            h.assertTrue(level.getFluidState(target).isEmpty() && actor.getMainHandItem().is(Items.WATER_BUCKET),"Allowed pickup failed");
            level.setBlockAndUpdate(target,Blocks.OAK_SLAB.defaultBlockState());
            profile.getRuleSet().ruleSets[1]=RegionRuleSet.RuleOverrideType.PREVENT;
            bucket(actor,Items.WATER_BUCKET);
            h.assertFalse(level.getBlockState(target).getValue(BlockStateProperties.WATERLOGGED),"Denied waterlogging changed block");
            profile.getRuleSet().ruleSets[1]=RegionRuleSet.RuleOverrideType.ALLOW;
            // The air above is a separate denied region: correct waterlogging checks the slab itself.
            var above=region(level,target.above(),new BlockPos(1,1,1)); above.getRuleSet().ruleSets[1]=RegionRuleSet.RuleOverrideType.PREVENT;
            try {
                bucket(actor,Items.WATER_BUCKET);
                h.assertTrue(level.getBlockState(target).getValue(BlockStateProperties.WATERLOGGED),"Waterlogging checked adjacent air instead of actual destination");
            } finally { remove(above); }
            profile.getRuleSet().ruleSets[0]=RegionRuleSet.RuleOverrideType.PREVENT;
            profile.getRuleSet().ruleSets[1]=RegionRuleSet.RuleOverrideType.PREVENT;
            var admin=player(level,floor,GameType.CREATIVE); bucket(admin,Items.BUCKET);
            h.assertFalse(level.getBlockState(target).getValue(BlockStateProperties.WATERLOGGED),"Creative operator bucket bypass failed");
        } finally { remove(profile); }
        h.succeed();
    }
    @GameTest(templateNamespace="cplots_twelfth_review", template="test_empty")
    public static void nativeTntExplosionPreservesDeniedBlocksAndContainerContents(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(2,3,2));
        var profile=region(level,pos.offset(-2,-2,-2),new BlockPos(5,5,5));
        var actor=player(level,pos,GameType.SURVIVAL);
        try {
            profile.getRuleSet().ruleSets[0]=RegionRuleSet.RuleOverrideType.PREVENT;
            for (var owner : Arrays.asList(actor,null)) {
                level.setBlockAndUpdate(pos,Blocks.CHEST.defaultBlockState());
                ((ChestBlockEntity)level.getBlockEntity(pos)).setItem(0,new ItemStack(Items.DIAMOND,7));
                var tnt=new PrimedTnt(level,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,owner);
                level.explode(tnt,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,4,Level.ExplosionInteraction.TNT);
                h.assertTrue(level.getBlockEntity(pos) instanceof ChestBlockEntity chest && chest.getItem(0).getCount()==7,"Explosion bypassed break PREVENT/emptied chest");
            }
            profile.getRuleSet().ruleSets[0]=RegionRuleSet.RuleOverrideType.ALLOW;
            level.setBlockAndUpdate(pos,Blocks.GLASS.defaultBlockState());
            level.explode(new PrimedTnt(level,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,actor),pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,4,Level.ExplosionInteraction.TNT);
            h.assertTrue(level.getBlockState(pos).isAir(),"Allowed explosion no longer destroys blocks");
            profile.getRuleSet().ruleSets[0]=RegionRuleSet.RuleOverrideType.PREVENT;
            level.setBlockAndUpdate(pos,Blocks.GLASS.defaultBlockState()); var admin=player(level,pos,GameType.CREATIVE);
            level.explode(new PrimedTnt(level,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,admin),pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,4,Level.ExplosionInteraction.TNT);
            h.assertTrue(level.getBlockState(pos).isAir(),"Creative operator explosion bypass failed");
        } finally { remove(profile); }
        h.succeed();
    }
    private static void channel(ServerLevel level,BlockPos source,BlockPos target,FlowingFluid fluid) {
        for(var cell:BlockPos.betweenClosed(source.offset(-2,-2,-2),source.offset(2,2,2))) level.setBlock(cell,Blocks.STONE.defaultBlockState(),2);
        level.setBlock(target,Blocks.AIR.defaultBlockState(),2);
        level.setBlock(source,fluid.getSource(false).createLegacyBlock(),2);
        level.getFluidState(source).tick(level,source);
    }
    @GameTest(templateNamespace="cplots_twelfth_review", template="test_empty")
    public static void tenantOverridesStillPermitBucketsAndExplosions(GameTestHelper h) {
        var level=h.getLevel(); var floor=h.absolutePos(new BlockPos(2,2,2)); var target=floor.above();
        var profile=region(level,target,new BlockPos(1,2,1)); var actor=player(level,floor,GameType.SURVIVAL);
        var rentPos=floor.west(2); level.setBlockAndUpdate(rentPos,BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        var rent=(RentAcceptorBlockEntity)level.getBlockEntity(rentPos); rent.onLoad(); profile.setRentAcceptor(rent);
        var team=RegionTeam.create("fluid_tenant_"+UUID.randomUUID(),actor,null);
        try {
            rent.rentType="Residential"; rent.refillRentTime(); rent.setResidentTeam(team);
            for(int rule=0;rule<3;rule++) {
                profile.getRuleSet().ruleSets[rule]=RegionRuleSet.RuleOverrideType.PREVENT;
                rent.regionRuleSetOverride.ruleSets[rule]=RegionRuleSet.RuleOverrideType.ALLOW;
            }
            level.setBlockAndUpdate(floor,Blocks.STONE.defaultBlockState()); level.setBlockAndUpdate(target,Blocks.AIR.defaultBlockState());
            bucket(actor,Items.LAVA_BUCKET);
            h.assertTrue(level.getFluidState(target).isSource(),"Tenant placement override ignored");
            bucket(actor,Items.BUCKET);
            h.assertTrue(level.getFluidState(target).isEmpty() && actor.getMainHandItem().is(Items.LAVA_BUCKET),"Tenant breaking override ignored on pickup");
            level.setBlockAndUpdate(target,Blocks.GLASS.defaultBlockState());
            level.explode(new PrimedTnt(level,target.getX()+.5,target.getY()+.5,target.getZ()+.5,actor),target.getX()+.5,target.getY()+.5,target.getZ()+.5,4,Level.ExplosionInteraction.TNT);
            h.assertTrue(level.getBlockState(target).isAir(),"Explosion ignored tenant breaking override");
        } finally { remove(profile); team.delete(); level.setBlockAndUpdate(rentPos,Blocks.AIR.defaultBlockState()); }
        h.succeed();
    }
    @GameTest(templateNamespace="cplots_twelfth_review", template="test_empty")
    public static void allRegisteredFlowingFluidsRespectPlotBorders(GameTestHelper h) {
        var level=h.getLevel(); var source=h.absolutePos(new BlockPos(3,5,3)); boolean enabled=CPlotsConfig.COMMON.containPlotFluids.get();
        // Discover all placeable source fluids, including modded BaseFlowingFluid implementations.
        // A fluid without a world block cannot spill into neighboring cells.
        var fluids=net.minecraft.core.registries.BuiltInRegistries.FLUID.stream()
                .filter(fluid->fluid instanceof FlowingFluid flowing && flowing.getSource()==flowing
                        && flowing.isSame(flowing.defaultFluidState().createLegacyBlock().getFluidState().getType()))
                .map(fluid->(FlowingFluid)fluid).toList();
        h.assertTrue(fluids.contains(Fluids.WATER) && fluids.contains(Fluids.LAVA),"Vanilla fluid coverage was lost");
        for(var namespace:List.of("crimeadditions","mekanism")) {
            if(net.neoforged.fml.ModList.get().isLoaded(namespace))
                h.assertTrue(fluids.stream().anyMatch(fluid->net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid).getNamespace().equals(namespace)),"Loaded mod supplied no tested world fluids: "+namespace);
        }
        CPlotsConfig.COMMON.containPlotFluids.set(true);
        try {
            for(FlowingFluid fluid:fluids) for(Direction direction:List.of(Direction.EAST,Direction.DOWN)) {
                var id=net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid);
                var target=source.relative(direction); var plot=region(level,source,new BlockPos(1,1,1)); plot.setType(RegionProfile.Type.RESIDENTIAL);
                try {
                    channel(level,source,target,fluid);
                    h.assertTrue(level.getFluidState(target).isEmpty(),"Fluid escaped plot: "+id+" "+direction);
                    var neighbor=region(level,target,new BlockPos(1,1,1)); neighbor.setType(RegionProfile.Type.COMMERCIAL);
                    try {
                        channel(level,source,target,fluid);
                        h.assertTrue(level.getFluidState(target).isEmpty(),"Fluid entered neighboring plot: "+id+" "+direction);
                    } finally { remove(neighbor); }
                    CPlotsConfig.COMMON.containPlotFluids.set(false); channel(level,source,target,fluid);
                    h.assertTrue(fluid.isSame(level.getFluidState(target).getType()),"Disabling containment did not restore flow: "+id+" "+direction);
                    CPlotsConfig.COMMON.containPlotFluids.set(true);
                } finally { remove(plot); }
                var inbound=region(level,target,new BlockPos(1,1,1)); inbound.setType(RegionProfile.Type.COMMERCIAL);
                try {
                    channel(level,source,target,fluid);
                    h.assertTrue(level.getFluidState(target).isEmpty(),"Outside fluid entered plot: "+id+" "+direction);
                } finally { remove(inbound); }
                channel(level,source,target,fluid);
                h.assertTrue(fluid.isSame(level.getFluidState(target).getType()),"Wilderness flow was blocked: "+id+" "+direction);
                var inside=region(level,source.offset(-1,-1,-1),new BlockPos(3,3,3)); inside.setType(RegionProfile.Type.RESIDENTIAL);
                try {
                    channel(level,source,target,fluid);
                    h.assertTrue(fluid.isSame(level.getFluidState(target).getType()),"Flow inside plot was blocked: "+id+" "+direction);
                } finally { remove(inside); }
            }
        } finally { CPlotsConfig.COMMON.containPlotFluids.set(enabled); }
        com.ashley.cplots.main.CPlots.LOGGER.info("Fluid containment regression passed for {} placeable fluids: {}",fluids.size(),
                fluids.stream().map(fluid->net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid).toString()).toList());
        h.succeed();
    }
    @GameTest(templateNamespace="cplots_twelfth_review", template="test_empty",timeoutTicks=150)
    public static void snapshotsWaitForLoadedVisibleEntitiesAndRetryWithoutLosingTenancy(GameTestHelper h) {
        h.runAfterDelay(20,()->{
            var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(1,2,1));
            level.setBlockAndUpdate(pos,BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
            var block=(RegionProtectorBlockEntity)level.getBlockEntity(pos); block.onLoad();
            block.profile.setOffset(new Location(level,2,0,0)); block.profile.setSize(new Location(level,2,4,2)); block.profile.setType(RegionProfile.Type.RESIDENTIAL); block.markUpdated();
            var start=pos.east(2); var chunk=new ChunkPos(start);
            var manager=((com.ashley.cplots.mixin.ServerLevelAccessor)level).cplots$entityManager();
            var visibility=((EntitySectionManagerAccessor)manager).cplots$chunkVisibility().get(chunk.toLong());
            var rentPos=pos.north(); level.setBlockAndUpdate(rentPos,BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
            var rent=(RentAcceptorBlockEntity)level.getBlockEntity(rentPos); rent.onLoad(); block.checkForRentAcceptors();
            var team=RegionTeam.create("ready_"+UUID.randomUUID(),h.makeMockPlayer(GameType.SURVIVAL),null);
            var id=EleventhReviewGameTests.id(block); var file=PlotTemplateSafety.file(level,id);
            var zombie=EntityType.ZOMBIE.create(level); zombie.setPos(Vec3.atCenterOf(start.above())); zombie.setNoGravity(true); zombie.setNoAi(true); zombie.setPersistenceRequired();
            level.addFreshEntity(zombie);
            try {
                rent.rentType="Residential"; rent.refillRentTime(); rent.setResidentTeam(team); var tenancy=PersistentPlots.tenant(block.profile).tenancyId;
                level.setBlockAndUpdate(start,Blocks.STONE.defaultBlockState());
                h.assertTrue(block.savePlot(),"Ready baseline snapshot failed"); var bytes=Files.readAllBytes(file); long time=block.lastSaveTime;
                var cached=level.getStructureManager().get(id).orElseThrow();
                manager.updateChunkStatus(chunk,Visibility.HIDDEN);
                h.assertFalse(block.savePlot(),"Hidden entities were silently omitted by save");
                h.assertFalse(block.loadPlotAutomatically(level),"Hidden entities were ignored by reset");
                h.assertTrue(!zombie.isRemoved() && team.getId().equals(rent.residentTeamID) && tenancy.equals(PersistentPlots.tenant(block.profile).tenancyId),"Unreadiness removed entities/tenancy");
                h.assertTrue(Arrays.equals(bytes,Files.readAllBytes(file)) && block.lastSaveTime==time && level.getStructureManager().get(id).orElseThrow()==cached,"Unreadiness replaced valid snapshot/cache/time");
                manager.updateChunkStatus(chunk,visibility);
                // Block chunks and visible sections can be ready while native entity I/O is still pending.
                var statusField=manager.getClass().getDeclaredField("chunkLoadStatuses"); statusField.setAccessible(true);
                @SuppressWarnings("unchecked") var statuses=(it.unimi.dsi.fastutil.longs.Long2ObjectMap<Object>)statusField.get(manager);
                var loaded=statuses.get(chunk.toLong()); Object pending=Arrays.stream(loaded.getClass().getEnumConstants()).filter(value->value.toString().equals("PENDING")).findFirst().orElseThrow();
                try {
                    statuses.put(chunk.toLong(),pending);
                    h.assertFalse(block.savePlot(),"Pending entity I/O was ignored by save");
                    h.assertFalse(block.loadPlot(level),"Pending entity I/O was ignored by load");
                    h.assertTrue(!zombie.isRemoved() && Arrays.equals(bytes,Files.readAllBytes(file)),"Pending I/O rejection changed entity/file");
                } finally { statuses.put(chunk.toLong(),loaded); }
                var retry=RegionProtectorBlockEntity.class.getDeclaredField("nextAutomaticResetCheck"); retry.setAccessible(true); retry.setLong(block,0);
                h.assertTrue(block.loadPlotAutomatically(level),"Readiness failure permanently suspended reset");
                h.assertTrue(zombie.isRemoved() && level.getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class,block.profile.getRegion()).size()==1,"Ready retry lost/duplicated saved entity");
                h.succeed();
            } catch(Exception error) { h.fail(error.toString()); }
            finally {
                manager.updateChunkStatus(chunk,visibility); team.delete();
                PlotSnapshotEntities.discard(level,level.getEntities((Entity)null,block.profile.getRegion(),entity->true));
                level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState()); level.setBlockAndUpdate(rentPos,Blocks.AIR.defaultBlockState());
                try { Files.deleteIfExists(file); } catch(Exception error) { throw new RuntimeException(error); } level.getStructureManager().remove(id);
            }
        });
    }
    @GameTest(templateNamespace="cplots_twelfth_review", template="test_empty")
    public static void adjacentWaterCannotSolidifyLavaAcrossAPlotBorder(GameTestHelper h) {
        var level=h.getLevel(); var source=h.absolutePos(new BlockPos(3,4,3)); var neighbor=source.east();
        var plot=region(level,source,new BlockPos(1,1,1)); plot.setType(RegionProfile.Type.RESIDENTIAL);
        boolean enabled=CPlotsConfig.COMMON.containPlotFluids.get(); CPlotsConfig.COMMON.containPlotFluids.set(true);
        try {
            channel(level,source,neighbor,Fluids.LAVA);
            level.setBlockAndUpdate(neighbor,Blocks.WATER.defaultBlockState());
            h.assertTrue(level.getBlockState(source).is(Blocks.LAVA),"Outside water solidified plot lava");
            CPlotsConfig.COMMON.containPlotFluids.set(false);
            h.assertTrue(net.neoforged.neoforge.fluids.FluidInteractionRegistry.canInteract(level,source),"Disabled containment blocked native interaction");
            h.assertTrue(level.getBlockState(source).is(Blocks.OBSIDIAN),"Normal water/lava conversion stopped working");
            CPlotsConfig.COMMON.containPlotFluids.set(true);
            plot.setSize(new Location(level,2,1,1));
            level.setBlockAndUpdate(source,Blocks.LAVA.defaultBlockState());
            h.assertTrue(level.getBlockState(source).is(Blocks.OBSIDIAN),"Water/lava conversion within one plot was blocked");
        } finally { remove(plot); CPlotsConfig.COMMON.containPlotFluids.set(enabled); }
        h.succeed();
    }
    @GameTest(templateNamespace="cplots_twelfth_review", template="test_empty")
    public static void ambiguousRentTypesRejectWholeConfigurationReload(GameTestHelper h) throws Exception {
        var file=Path.of(CPlotsRef.CONFIG_DIR).resolve("RentAcceptorTypes.json"); var cache=file.resolveSibling("Plots.last-valid.json");
        byte[] original=Files.readAllBytes(file), cached=Files.exists(cache)?Files.readAllBytes(cache):null;
        var types=RentAcceptorTypesFile.list; var limits=PlotBlockPlaceLimitFile.list; var definitions=PlotsFile.list; long revision=PlotsFile.revision;
        try {
            Files.writeString(file,"{\"Residential\":3,\"residential\":1,\"Commercial\":2}");
            var messages=new ArrayList<String>();
            h.assertFalse(PlotsFile.reloadConfiguration(messages::add),"Conflicting limits were accepted");
            h.assertTrue(messages.stream().anyMatch(message->message.contains("reload failed")),"Operator did not receive reload failure");
            h.assertTrue(types==RentAcceptorTypesFile.list && limits==PlotBlockPlaceLimitFile.list && definitions==PlotsFile.list && revision==PlotsFile.revision,"Rejected types partially published");
            h.assertTrue(cached==null ? !Files.exists(cache) : Arrays.equals(cached,Files.readAllBytes(cache)),"Rejected types changed definition cache");
        } finally { Files.write(file,original); }
        h.succeed();
    }
}
