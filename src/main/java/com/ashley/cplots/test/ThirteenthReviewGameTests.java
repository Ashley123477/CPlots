package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.*;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import com.ashley.cplots.config.CPlotsConfig;
import com.ashley.cplots.registry.BlockRegistry;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.*;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.*;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;
import java.nio.file.*;
import java.util.*;

/** Native protection and snapshot regressions for release 1.0.24. */
@GameTestHolder("cplots_thirteenth_review") @PrefixGameTestTemplate(false)
public final class ThirteenthReviewGameTests {
    private static RegionProfile profile(GameTestHelper h,BlockPos start,BlockPos size) {
        var profile=new RegionProfile(h.getLevel(),new Location(h.getLevel(),start));
        profile.setOffset(new Location(h.getLevel(),0,0,0)); profile.setSize(new Location(h.getLevel(),size));
        profile.setType(RegionProfile.Type.RESIDENTIAL); profile.setPriority(Integer.MAX_VALUE);
        for(int i=0;i<6;i++) profile.getRuleSet().ruleSets[i]=RegionRuleSet.RuleOverrideType.PREVENT;
        RegionHelper.allProfiles.put(new RegionHelper.RegionKey(h.getLevel().dimension(),start),profile); return profile;
    }
    private static void remove(RegionProfile profile) { RegionHelper.allProfiles.values().removeIf(value->value==profile); }
    private static RegionProfile liveProfile(GameTestHelper h,BlockPos start,BlockPos size) {
        // Longer-running tests must survive the normal orphan-profile cleanup and protector ticker.
        var control=start.above(8); var level=h.getLevel();
        level.setBlockAndUpdate(control,BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
        var block=(RegionProtectorBlockEntity)level.getBlockEntity(control); block.onLoad();
        var profile=block.profile; profile.setOffset(new Location(level,start.subtract(control))); profile.setSize(new Location(level,size));
        profile.setType(RegionProfile.Type.RESIDENTIAL); profile.setPriority(Integer.MAX_VALUE); rules(profile,RegionRuleSet.RuleOverrideType.PREVENT); block.markUpdated();
        return profile;
    }
    private static void liveRules(RegionProfile profile,RegionRuleSet.RuleOverrideType rule,int... indexes) {
        // Native onLoad may install a new ledger-owned profile; update the current block view.
        var block=(RegionProtectorBlockEntity)profile.getLevel().getBlockEntity(profile.getOrigin().getBlockPos());
        if(indexes.length==0) rules(block.profile,rule);
        else for(int index:indexes) block.profile.getRuleSet().ruleSets[index]=rule;
        block.markUpdated();
    }
    private static ServerPlayer actor(GameTestHelper h,BlockPos pos,GameType mode) {
        var player=new ServerPlayer(h.getLevel().getServer(),h.getLevel(),new GameProfile(UUID.randomUUID(),"review_actor"),ClientInformation.createDefault()) {
            @Override public boolean hasPermissions(int permission) { return permission<=2; }
        };
        new ServerGamePacketListenerImpl(player.server,new Connection(PacketFlow.SERVERBOUND),player,CommonListenerCookie.createInitial(player.getGameProfile(),false)) {
            @Override public void send(Packet<?> packet) { }
            @Override public void send(Packet<?> packet,PacketSendListener listener) { }
        };
        player.gameMode.changeGameModeForPlayer(mode); player.setPos(Vec3.atCenterOf(pos)); return player;
    }
    private static ItemStack dispense(ServerLevel level,BlockPos pos,ItemStack stack) throws Exception {
        var block=(DispenserBlockEntity)level.getBlockEntity(pos); block.clearContent(); block.setItem(0,stack);
        var method=DispenserBlock.class.getDeclaredMethod("dispenseFrom",ServerLevel.class,net.minecraft.world.level.block.state.BlockState.class,BlockPos.class);
        method.setAccessible(true); method.invoke(Blocks.DISPENSER,level,level.getBlockState(pos),pos);
        return block.getItem(0);
    }
    private static void rules(RegionProfile profile,RegionRuleSet.RuleOverrideType rule) { Arrays.fill(profile.getRuleSet().ruleSets,rule); }
    @GameTest(templateNamespace="cplots_thirteenth_review",template="test_empty")
    public static void everyRegisteredFluidBucketRespectsDispenserBordersAndPermissions(GameTestHelper h) throws Exception {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(2,3,2)); var target=pos.east();
        var region=profile(h,target,new BlockPos(1,1,1)); boolean old=CPlotsConfig.COMMON.containPlotFluids.get(); CPlotsConfig.COMMON.containPlotFluids.set(true);
        var fixtureBehaviors=new HashSet<net.minecraft.world.item.Item>();
        try {
            level.setBlockAndUpdate(pos,Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING,Direction.EAST));
            level.setBlockAndUpdate(target,Blocks.AIR.defaultBlockState());
            h.assertFalse(PlotFluidRules.canFlow(level,pos,target),"Boundary not protected");
            var fluids=net.minecraft.core.registries.BuiltInRegistries.FLUID.stream()
                    .filter(fluid->fluid instanceof net.minecraft.world.level.material.FlowingFluid flowing && flowing.getSource()==flowing
                            && flowing.isSame(flowing.defaultFluidState().createLegacyBlock().getFluidState().getType())).toList();
            var checked=new ArrayList<String>();
            for(var fluid:fluids) {
                var bucket=fluid.getBucket(); var name=net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid).toString();
                h.assertTrue(bucket instanceof DispensibleContainerItem,"Placeable fluid lacks dispenser container: "+name);
                // Some fixture mods do not register their buckets for dispensing. Use vanilla's generic
                // container behavior for those buckets to test the shared guard, then restore the registry.
                if(!DispenserBlock.DISPENSER_REGISTRY.containsKey(bucket)) {
                    fixtureBehaviors.add(bucket);
                    DispenserBlock.registerBehavior(bucket,DispenserBlock.DISPENSER_REGISTRY.get(Items.WATER_BUCKET));
                }
                rules(region,RegionRuleSet.RuleOverrideType.ALLOW); CPlotsConfig.COMMON.containPlotFluids.set(true);
                level.setBlockAndUpdate(target,Blocks.AIR.defaultBlockState());
                var denied=dispense(level,pos,new ItemStack(bucket));
                h.assertTrue(level.getFluidState(target).isEmpty() && denied.is(bucket) && denied.getCount()==1,"Fluid crossed dispenser border: "+name);
                CPlotsConfig.COMMON.containPlotFluids.set(false); region.getRuleSet().ruleSets[1]=RegionRuleSet.RuleOverrideType.PREVENT;
                denied=dispense(level,pos,new ItemStack(bucket));
                h.assertTrue(level.getFluidState(target).isEmpty() && denied.is(bucket),"Dispenser ignored placement PREVENT: "+name);
                rules(region,RegionRuleSet.RuleOverrideType.ALLOW);
                region.getRuleSet().ruleSets[2]=RegionRuleSet.RuleOverrideType.PREVENT;
                denied=dispense(level,pos,new ItemStack(bucket));
                h.assertTrue(level.getFluidState(target).isEmpty() && denied.is(bucket),"Dispenser ignored use PREVENT: "+name);
                rules(region,RegionRuleSet.RuleOverrideType.ALLOW);
                var empty=dispense(level,pos,new ItemStack(bucket));
                h.assertTrue(fluid.isSame(level.getFluidState(target).getType()) && empty.is(Items.BUCKET),"Allowed dispenser placement failed: "+name);
                CPlotsConfig.COMMON.containPlotFluids.set(true);
                denied=dispense(level,pos,new ItemStack(Items.BUCKET));
                h.assertTrue(level.getFluidState(target).isSource() && denied.is(Items.BUCKET),"Dispenser drained across border: "+name);
                CPlotsConfig.COMMON.containPlotFluids.set(false); region.getRuleSet().ruleSets[0]=RegionRuleSet.RuleOverrideType.PREVENT;
                denied=dispense(level,pos,new ItemStack(Items.BUCKET));
                h.assertTrue(level.getFluidState(target).isSource() && denied.is(Items.BUCKET),"Dispenser ignored breaking PREVENT: "+name);
                rules(region,RegionRuleSet.RuleOverrideType.ALLOW);
                var filled=dispense(level,pos,new ItemStack(Items.BUCKET));
                h.assertTrue(level.getFluidState(target).isEmpty() && filled.is(bucket),"Allowed dispenser pickup failed: "+name);
                // Same plot, including the dispenser itself, must still work with containment enabled.
                region.setOffset(new Location(level,-1,0,0)); region.setSize(new Location(level,2,1,1));
                CPlotsConfig.COMMON.containPlotFluids.set(true);
                empty=dispense(level,pos,new ItemStack(bucket));
                h.assertTrue(fluid.isSame(level.getFluidState(target).getType()) && empty.is(Items.BUCKET),"Internal dispenser placement blocked: "+name);
                filled=dispense(level,pos,new ItemStack(Items.BUCKET));
                h.assertTrue(level.getFluidState(target).isEmpty() && filled.is(bucket),"Internal dispenser pickup blocked: "+name);
                region.setOffset(new Location(level,0,0,0)); region.setSize(new Location(level,1,1,1)); checked.add(name);
            }
            rules(region,RegionRuleSet.RuleOverrideType.PREVENT); CPlotsConfig.COMMON.containPlotFluids.set(true);
            int before=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(pos).inflate(3)).size();
            dispense(level,pos,new ItemStack(Items.COBBLESTONE));
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(pos).inflate(3)).size()>before,"Non-fluid dispensing was blocked");
            com.ashley.cplots.main.CPlots.LOGGER.info("Dispenser protection passed for {} fluid buckets ({} test-only generic behavior registrations): {}",checked.size(),fixtureBehaviors.size(),checked);
        } finally { fixtureBehaviors.forEach(DispenserBlock.DISPENSER_REGISTRY::remove); remove(region); CPlotsConfig.COMMON.containPlotFluids.set(old); }
        h.succeed();
    }
    @GameTest(templateNamespace="cplots_thirteenth_review",template="test_empty",timeoutTicks=60)
    public static void nativePistonDeniesProtectedDestinationAndStillAllowsNormalMovement(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(1,3,2)); var target=pos.east(2);
        var region=liveProfile(h,target,new BlockPos(1,1,1));
        level.setBlockAndUpdate(pos,Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING,Direction.EAST));
        level.setBlockAndUpdate(pos.east(),Blocks.DIAMOND_BLOCK.defaultBlockState()); level.setBlockAndUpdate(target,Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos.west(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        h.runAfterDelay(8,()->{
            h.assertTrue(level.getBlockState(target).isAir() && level.getBlockState(pos.east()).is(Blocks.DIAMOND_BLOCK),"Piston changed protected destination");
            liveRules(region,RegionRuleSet.RuleOverrideType.ALLOW);
            level.setBlockAndUpdate(pos.west(),Blocks.AIR.defaultBlockState()); level.setBlockAndUpdate(pos.west(),Blocks.REDSTONE_BLOCK.defaultBlockState());
            h.runAfterDelay(8,()->{
                try { h.assertTrue(level.getBlockState(target).is(Blocks.DIAMOND_BLOCK),"Allowed piston movement failed"); h.succeed(); }
                finally { remove(region); level.setBlockAndUpdate(region.getOrigin().getBlockPos(),Blocks.AIR.defaultBlockState()); level.setBlockAndUpdate(pos.west(),Blocks.AIR.defaultBlockState()); }
            });
        });
    }
    @GameTest(templateNamespace="cplots_thirteenth_review",template="test_empty",timeoutTicks=70)
    public static void nativeStickyRetractionPreservesProtectedSourceThenResumes(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(1,3,2)); var target=pos.east(2);
        var region=liveProfile(h,target,new BlockPos(1,1,1)); liveRules(region,RegionRuleSet.RuleOverrideType.ALLOW);
        level.setBlockAndUpdate(pos,Blocks.STICKY_PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING,Direction.EAST));
        level.setBlockAndUpdate(pos.east(),Blocks.DIAMOND_BLOCK.defaultBlockState()); level.setBlockAndUpdate(target,Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos.west(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        h.runAfterDelay(8,()->{
            h.assertTrue(level.getBlockState(target).is(Blocks.DIAMOND_BLOCK),"Sticky fixture did not extend");
            liveRules(region,RegionRuleSet.RuleOverrideType.PREVENT,0);
            level.setBlockAndUpdate(pos.west(),Blocks.AIR.defaultBlockState());
            h.runAfterDelay(8,()->{
                h.assertTrue(level.getBlockState(target).is(Blocks.DIAMOND_BLOCK) && level.getBlockState(pos).getValue(net.minecraft.world.level.block.piston.PistonBaseBlock.EXTENDED),"Sticky retraction moved protected source");
                liveRules(region,RegionRuleSet.RuleOverrideType.ALLOW,0);
                // A plain neighbour update (not a same-tick redstone pulse, whose ordering is timing-dependent) re-checks the unpowered piston.
                level.updateNeighborsAt(pos.west(),Blocks.AIR);
                h.runAfterDelay(8,()->{
                    try { h.assertTrue(level.getBlockState(pos.east()).is(Blocks.DIAMOND_BLOCK) && level.getBlockState(target).isAir(),"Allowed sticky pull did not resume"); h.succeed(); }
                    finally { remove(region); level.setBlockAndUpdate(region.getOrigin().getBlockPos(),Blocks.AIR.defaultBlockState()); }
                });
            });
        });
    }
    @GameTest(templateNamespace="cplots_thirteenth_review",template="test_empty")
    public static void explosionsRespectFrameDamageRulesAndCreativeOperatorBypass(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(2,12,2)); var region=profile(h,pos.offset(-1,-1,-1),new BlockPos(4,4,4));
        try {
            for(int scenario=0;scenario<3;scenario++) {
                level.setBlockAndUpdate(pos.south(),Blocks.STONE.defaultBlockState()); var frame=new ItemFrame(level,pos,Direction.NORTH);
                frame.setItem(new ItemStack(Items.DIAMOND)); level.addFreshEntity(frame);
                region.getRuleSet().ruleSets[3]=scenario==1 ? RegionRuleSet.RuleOverrideType.ALLOW : RegionRuleSet.RuleOverrideType.PREVENT;
                var owner=actor(h,pos.west(3),scenario==2 ? GameType.CREATIVE : GameType.SURVIVAL);
                try {
                    var blast=pos.north();
                    level.explode(new PrimedTnt(level,blast.getX()+.5,blast.getY()+.5,blast.getZ()+.5,owner),blast.getX()+.5,blast.getY()+.5,blast.getZ()+.5,4,Level.ExplosionInteraction.TNT);
                    if(scenario==0) h.assertTrue(!frame.isRemoved() && frame.getItem().is(Items.DIAMOND),"Protected frame or contents were destroyed");
                    else h.assertTrue(frame.isRemoved() || frame.getItem().isEmpty(),"Allowed/operator explosion was denied");
                } finally { frame.discard(); }
            }
        } finally { remove(region); }
        h.succeed();
    }
    @GameTest(templateNamespace="cplots_thirteenth_review",template="test_empty",timeoutTicks=120)
    public static void unresolvedEquipmentRefusesResetWithoutChangingEntitiesOrSnapshot(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(1,2,1)); var start=pos.east(2);
        SnapshotTestChunks.prepare(h,start,new BlockPos(4,4,4),()->{
            level.setBlockAndUpdate(pos,BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
            var block=(RegionProtectorBlockEntity)level.getBlockEntity(pos); block.onLoad();
            block.profile.setOffset(new Location(level,2,0,0)); block.profile.setSize(new Location(level,4,4,4)); block.profile.setType(RegionProfile.Type.RESIDENTIAL); block.markUpdated();
            var stand=EntityType.ARMOR_STAND.create(level); stand.setPos(Vec3.atCenterOf(start.above())); stand.setNoGravity(true);
            stand.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.DIAMOND)); stand.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET)); level.addFreshEntity(stand);
            var frame=new ItemFrame(level,start.east(2).above(),Direction.NORTH); frame.setItem(new ItemStack(Items.EMERALD)); level.addFreshEntity(frame);
            var rentPos=pos.north(); level.setBlockAndUpdate(rentPos,BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
            var rent=(com.ashley.cplots.block.entity.RentAcceptorBlockEntity)level.getBlockEntity(rentPos); rent.onLoad(); block.checkForRentAcceptors();
            var team=com.ashley.cplots.team.RegionTeam.create("equipment_"+UUID.randomUUID(),h.makeMockPlayer(GameType.SURVIVAL),null);
            rent.rentType="Residential"; rent.refillRentTime(); rent.setResidentTeam(team);
            var tenancy=com.ashley.cplots.persistence.PersistentPlots.tenant(block.profile).tenancyId;
            var id=EleventhReviewGameTests.id(block); var file=PlotTemplateSafety.file(level,id);
            try {
                h.assertTrue(block.savePlot(),"Could not save valid equipment fixture");
                var good=NbtIo.readCompressed(file,NbtAccounter.unlimitedHeap());
                var cached=level.getStructureManager().get(id).orElseThrow();
                for(String slot:List.of("HandItems","ArmorItems","Item","components","legacy","malformed")) {
                    var snapshot=good.copy(); CompoundTag data=null;
                    for(Tag raw:snapshot.getList("entities",Tag.TAG_COMPOUND)) {
                        var candidate=((CompoundTag)raw).getCompound("nbt");
                        if(candidate.getString("id").equals(slot.equals("Item") ? "minecraft:item_frame" : "minecraft:armor_stand")) data=candidate;
                    }
                    h.assertTrue(data!=null,"Expected fixture absent");
                    var held=slot.equals("Item") ? data.getCompound("Item")
                            : data.getList(slot.equals("ArmorItems") ? "ArmorItems" : "HandItems",Tag.TAG_COMPOUND).getCompound(slot.equals("ArmorItems") ? 3 : 0);
                    if(slot.equals("components")) { var components=new CompoundTag(); components.putInt("missing_mod:component",1); held.put("components",components); }
                    else if(slot.equals("legacy")) { held.remove("count"); held.putByte("Count",(byte)1); }
                    else if(slot.equals("malformed")) data.putString("HandItems","invalid");
                    else held.putString("id","missing_mod:valuable_equipment");
                    NbtIo.writeCompressed(snapshot,file); var bytes=Files.readAllBytes(file);
                    h.assertFalse(PlotTemplateSafety.canRead(level,id),"Invalid equipment accepted: "+slot);
                    h.assertFalse(block.loadPlot(level),"Invalid equipment reset succeeded: "+slot);
                    h.assertTrue(!stand.isRemoved() && stand.getMainHandItem().is(Items.DIAMOND) && stand.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET)
                            && !frame.isRemoved() && frame.getItem().is(Items.EMERALD),"Rejected reset changed equipment/entities: "+slot);
                    h.assertTrue(team.getId().equals(rent.residentTeamID) && tenancy.equals(com.ashley.cplots.persistence.PersistentPlots.tenant(block.profile).tenancyId),"Rejected reset changed tenancy");
                    h.assertTrue(Arrays.equals(bytes,Files.readAllBytes(file)) && level.getStructureManager().get(id).orElseThrow()==cached,"Rejected reset changed file/cache");
                }
                NbtIo.writeCompressed(good,file); level.getStructureManager().remove(id);
                h.assertTrue(block.loadPlot(level),"Repaired snapshot did not load");
                var restored=level.getEntitiesOfClass(ArmorStand.class,block.profile.getRegion());
                h.assertTrue(stand.isRemoved() && restored.size()==1 && restored.getFirst().getMainHandItem().is(Items.DIAMOND)
                        && restored.getFirst().getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET),"Valid equipment failed round trip");
            } finally {
                team.delete();
                PlotSnapshotEntities.discard(level,level.getEntities((Entity)null,block.profile.getRegion(),entity->true));
                Files.deleteIfExists(file); level.getStructureManager().remove(id); level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState()); level.setBlockAndUpdate(rentPos,Blocks.AIR.defaultBlockState());
            }
            h.succeed();
        });
    }
    @GameTest(templateNamespace="cplots_thirteenth_review",template="test_empty",timeoutTicks=200)
    public static void paintingsKeepAnchorsVariantsAndWallSupportAcrossRepeatedResets(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(200,20,200)); var start=pos.east(2);
        SnapshotTestChunks.prepare(h,start,new BlockPos(8,8,8),()->{
            level.setBlockAndUpdate(pos,BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
            var block=(RegionProtectorBlockEntity)level.getBlockEntity(pos); block.onLoad();
            block.profile.setOffset(new Location(level,2,0,0)); block.profile.setSize(new Location(level,8,8,8)); block.profile.setType(RegionProfile.Type.RESIDENTIAL); block.markUpdated();
            var anchor=start.offset(3,2,3); var id=EleventhReviewGameTests.id(block); var file=PlotTemplateSafety.file(level,id);
            try {
                for(String variantName:List.of("kebab","pool","wanderer","match","pointer")) for(Direction direction:Direction.Plane.HORIZONTAL) {
                    PlotSnapshotEntities.discard(level,level.getEntities((Entity)null,block.profile.getRegion(),entity->true));
                    for(var cell:BlockPos.betweenClosed(start,start.offset(7,7,7))) level.setBlock(cell,Blocks.AIR.defaultBlockState(),2);
                    var support=anchor.relative(direction.getOpposite());
                    for(int across=-2;across<=3;across++) for(int up=-1;up<=4;up++) {
                        var cell=support.relative(direction.getClockWise(),across).above(up);
                        level.setBlock(cell,Blocks.STONE.defaultBlockState(),2);
                    }
                    var variant=level.registryAccess().registryOrThrow(Registries.PAINTING_VARIANT).getHolderOrThrow(ResourceKey.create(Registries.PAINTING_VARIANT,ResourceLocation.withDefaultNamespace(variantName)));
                    var painting=new Painting(level,anchor,direction,variant); level.addFreshEntity(painting);
                    h.assertTrue(painting.survives(),"Invalid painting wall fixture: "+variantName+" "+direction);
                    h.assertTrue(block.savePlot(),"Could not save painting: "+variantName+" "+direction);
                    for(int pass=0;pass<2;pass++) {
                        h.assertTrue(block.loadPlot(level),"Painting reset failed: "+variantName+" "+direction);
                        var restored=level.getEntitiesOfClass(Painting.class,block.profile.getRegion());
                        h.assertTrue(restored.size()==1,"Painting was lost or duplicated"); var current=restored.getFirst();
                        h.assertTrue(current.getPos().equals(anchor) && current.getVariant().equals(variant) && current.getDirection()==direction,"Painting anchor/variant/facing changed: "+variantName+" "+direction);
                        for(int tick=0;tick<105;tick++) current.tick();
                        h.assertTrue(!current.isRemoved() && current.survives(),"Restored painting fell off its wall");
                    }
                }
                h.succeed();
            } finally {
                PlotSnapshotEntities.discard(level,level.getEntities((Entity)null,block.profile.getRegion(),entity->true));
                Files.deleteIfExists(file); level.getStructureManager().remove(id); level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
            }
        });
    }

    @GameTest(templateNamespace="cplots_thirteenth_review",template="test_empty")
    public static void pistonChecksOriginsDestructionStickyPullsAndSlimePayloads(GameTestHelper h) {
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(2,4,2)); var source=pos.east(); var target=pos.east(2);
        var region=profile(h,source,new BlockPos(1,1,1));
        try {
            level.setBlockAndUpdate(pos,Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING,Direction.EAST));
            level.setBlockAndUpdate(source,Blocks.DIAMOND_BLOCK.defaultBlockState()); level.setBlockAndUpdate(target,Blocks.AIR.defaultBlockState());
            rules(region,RegionRuleSet.RuleOverrideType.ALLOW); region.getRuleSet().ruleSets[0]=RegionRuleSet.RuleOverrideType.PREVENT;
            h.assertTrue(net.neoforged.neoforge.event.EventHooks.onPistonMovePre(level,pos,Direction.EAST,true),"Protected source moved");
            rules(region,RegionRuleSet.RuleOverrideType.ALLOW);
            h.assertFalse(net.neoforged.neoforge.event.EventHooks.onPistonMovePre(level,pos,Direction.EAST,true),"Allowed push was blocked");
            level.setBlockAndUpdate(source,Blocks.SHORT_GRASS.defaultBlockState()); region.getRuleSet().ruleSets[0]=RegionRuleSet.RuleOverrideType.PREVENT;
            h.assertTrue(net.neoforged.neoforge.event.EventHooks.onPistonMovePre(level,pos,Direction.EAST,true),"Protected fragile block was destroyed");
            level.setBlockAndUpdate(pos,Blocks.STICKY_PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING,Direction.EAST).setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.EXTENDED,true));
            level.setBlockAndUpdate(source,Blocks.PISTON_HEAD.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonHeadBlock.FACING,Direction.EAST).setValue(net.minecraft.world.level.block.piston.PistonHeadBlock.TYPE,net.minecraft.world.level.block.state.properties.PistonType.STICKY));
            level.setBlockAndUpdate(target,Blocks.DIAMOND_BLOCK.defaultBlockState());
            rules(region,RegionRuleSet.RuleOverrideType.ALLOW); region.setOffset(new Location(level,1,0,0)); region.getRuleSet().ruleSets[0]=RegionRuleSet.RuleOverrideType.PREVENT;
            h.assertTrue(net.neoforged.neoforge.event.EventHooks.onPistonMovePre(level,pos,Direction.EAST,false),"Sticky piston pulled protected source");
            level.setBlockAndUpdate(pos,Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING,Direction.EAST).setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.EXTENDED,true));
            h.assertFalse(net.neoforged.neoforge.event.EventHooks.onPistonMovePre(level,pos,Direction.EAST,false),"Normal retraction checked an unrelated block");
            level.setBlockAndUpdate(pos,Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING,Direction.EAST));
            level.setBlockAndUpdate(source,Blocks.SLIME_BLOCK.defaultBlockState()); level.setBlockAndUpdate(source.north(),Blocks.DIAMOND_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(target,Blocks.AIR.defaultBlockState()); level.setBlockAndUpdate(target.north(),Blocks.AIR.defaultBlockState());
            region.setOffset(new Location(level,1,0,-1)); rules(region,RegionRuleSet.RuleOverrideType.ALLOW); region.getRuleSet().ruleSets[1]=RegionRuleSet.RuleOverrideType.PREVENT;
            h.assertTrue(net.neoforged.neoforge.event.EventHooks.onPistonMovePre(level,pos,Direction.EAST,true),"Attached slime payload bypassed destination guard");
        } finally { remove(region); }
        h.succeed();
    }

    @GameTest(templateNamespace="cplots_thirteenth_review",template="test_empty")
    public static void fluidCapabilityContainersUseTheSameDispatcherGuard(GameTestHelper h) throws Exception {
        if(!net.neoforged.fml.ModList.get().isLoaded("mekanism")) { h.succeed(); return; }
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(2,4,2)); var target=pos.east();
        var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mekanism","basic_fluid_tank"));
        var stack=new ItemStack(item); var handler=net.neoforged.neoforge.fluids.FluidUtil.getFluidHandler(stack).orElseThrow();
        handler.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,1000),net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        stack=handler.getContainer(); h.assertFalse(item instanceof BucketItem,"Capability fixture is a bucket");
        var previous=DispenserBlock.DISPENSER_REGISTRY.get(item); boolean old=CPlotsConfig.COMMON.containPlotFluids.get();
        var region=profile(h,target,new BlockPos(1,1,1)); var calls=new int[1];
        try {
            DispenserBlock.registerBehavior(item,(source,contents)->{ calls[0]++; source.level().setBlockAndUpdate(target,Blocks.WATER.defaultBlockState()); contents.shrink(1); return contents; });
            level.setBlockAndUpdate(pos,Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING,Direction.EAST)); level.setBlockAndUpdate(target,Blocks.AIR.defaultBlockState());
            CPlotsConfig.COMMON.containPlotFluids.set(true); rules(region,RegionRuleSet.RuleOverrideType.ALLOW);
            var before=stack.copy(); var result=dispense(level,pos,stack);
            h.assertTrue(calls[0]==0 && ItemStack.matches(before,result) && level.getBlockState(target).isAir(),"Modded capability behavior bypassed containment");
            CPlotsConfig.COMMON.containPlotFluids.set(false); rules(region,RegionRuleSet.RuleOverrideType.PREVENT);
            result=dispense(level,pos,result); h.assertTrue(calls[0]==0 && ItemStack.matches(before,result),"Capability behavior bypassed PREVENT");
            rules(region,RegionRuleSet.RuleOverrideType.ALLOW); dispense(level,pos,result);
            h.assertTrue(calls[0]==1 && level.getFluidState(target).isSource(),"Allowed custom registered behavior failed");
            DispenserBlock.registerBehavior(item,(source,contents)->{ calls[0]++; source.level().setBlockAndUpdate(target,Blocks.AIR.defaultBlockState()); contents.shrink(1); return contents; });
            var empty=new ItemStack(item); var emptyBefore=empty.copy();
            CPlotsConfig.COMMON.containPlotFluids.set(true); result=dispense(level,pos,empty);
            h.assertTrue(calls[0]==1 && ItemStack.matches(emptyBefore,result) && level.getFluidState(target).isSource(),"Empty capability container drained across border");
            CPlotsConfig.COMMON.containPlotFluids.set(false); rules(region,RegionRuleSet.RuleOverrideType.PREVENT); result=dispense(level,pos,result);
            h.assertTrue(calls[0]==1 && ItemStack.matches(emptyBefore,result),"Empty capability container bypassed PREVENT");
            rules(region,RegionRuleSet.RuleOverrideType.ALLOW); dispense(level,pos,result);
            h.assertTrue(calls[0]==2 && level.getFluidState(target).isEmpty(),"Allowed custom pickup behavior failed");
        } finally { DispenserBlock.DISPENSER_REGISTRY.put(item,previous); remove(region); CPlotsConfig.COMMON.containPlotFluids.set(old); }
        h.succeed();
    }
}

