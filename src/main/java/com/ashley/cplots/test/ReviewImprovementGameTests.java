package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.PlotBlockCounter;
import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.event.RegionProtectorEvents;
import com.ashley.cplots.file.PlotBlockPlaceLimitFile;
import com.ashley.cplots.packet.*;
import com.ashley.cplots.persistence.PersistentPlots;
import com.ashley.cplots.persistence.PlotLedger;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Sequential checks in an isolated development world; real placement hooks and operator handlers. */
@GameTestHolder("cplots_review_improvements") @PrefixGameTestTemplate(false)
public final class ReviewImprovementGameTests {
    private static final class Operator extends ServerPlayer {
        final List<String> messages = new ArrayList<>();
        Operator(ServerLevel level, BlockPos pos) {
            super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "review_operator"), ClientInformation.createDefault());
            setPos(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
        }
        @Override public boolean isCreative() { return true; }
        @Override public boolean hasPermissions(int permission) { return true; }
        @Override public void sendSystemMessage(Component message) { messages.add(message.getString()); }
    }
    private static void send(Operator operator, PlotPayload packet) {
        var context = (IPayloadContext) Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(), new Class<?>[]{IPayloadContext.class}, (proxy, method, args) -> {
            if (method.getName().equals("player")) return operator;
            if (method.getName().equals("enqueueWork")) { ((Runnable) args[0]).run(); return CompletableFuture.completedFuture(null); }
            throw new UnsupportedOperationException(method.getName());
        });
        if (packet instanceof RegionProtectorPacket protector) protector.handle(() -> new NetworkEvent.Context(context));
        else if (packet instanceof RentAcceptorPacket rent) rent.handle(() -> new NetworkEvent.Context(context));
    }
    private static void bounds(RegionProtectorBlockEntity protector, BlockPos offset, BlockPos size) {
        protector.profile.setOffset(new Location(protector.getLevel(), offset));
        protector.profile.setSize(new Location(protector.getLevel(), size));
        protector.profile.getRuleSet().ruleSets[1] = RegionRuleSet.RuleOverrideType.ALLOW;
        protector.profile.setType(RegionProfile.Type.COMMERCIAL);
        protector.markUpdated();
    }
    private static void placement(GameTestHelper h, RegionProtectorBlockEntity protector) {
        var level = h.getLevel(); var foot = protector.getBlockPos().east();
        level.setBlockAndUpdate(foot.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(foot.east().below(), Blocks.STONE.defaultBlockState());
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(foot.getX() + .5, foot.getY() + .5, foot.getZ() + .5); player.setYRot(-90);
        var hit = new BlockHitResult(Vec3.atCenterOf(foot.below()).add(0, .5, 0), Direction.UP, foot.below(), false);
        bounds(protector, new BlockPos(2,0,0), new BlockPos(1,2,1));
        protector.profile.getRuleSet().ruleSets[1] = RegionRuleSet.RuleOverrideType.PREVENT; protector.markUpdated();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_BED));
        var result = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        h.assertTrue(result == InteractionResult.FAIL, "Bed extending across a protected boundary was accepted");
        h.assertTrue(level.isEmptyBlock(foot) && level.isEmptyBlock(foot.east()), "Denied bed was not fully rolled back");
        h.assertValueEqual(player.getMainHandItem().getCount(), 1, "Denied bed consumed its item");
        protector.profile.getRuleSet().ruleSets[1] = RegionRuleSet.RuleOverrideType.ALLOW; protector.markUpdated();
        result = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        h.assertTrue(result.consumesAction(), "Permitted bed placement was rejected");
        h.assertTrue(level.getBlockState(foot).is(Blocks.RED_BED) && level.getBlockState(foot.east()).is(Blocks.RED_BED), "Permitted bed lost one half");
        level.setBlockAndUpdate(foot, Blocks.AIR.defaultBlockState()); level.setBlockAndUpdate(foot.east(), Blocks.AIR.defaultBlockState());

        bounds(protector, new BlockPos(1,1,0), new BlockPos(1,1,1));
        protector.profile.getRuleSet().ruleSets[1] = RegionRuleSet.RuleOverrideType.PREVENT; protector.markUpdated();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_DOOR));
        result = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        h.assertTrue(result == InteractionResult.FAIL && level.isEmptyBlock(foot) && level.isEmptyBlock(foot.above()), "Door upper half bypassed protection");

        // Secondary positions must also enforce their own block type and placement limit.
        bounds(protector, new BlockPos(1,0,0), new BlockPos(2,1,1));
        var originalLimits = PlotBlockPlaceLimitFile.list;
        try {
            PlotBlockPlaceLimitFile.list = new ArrayList<>(List.of(new PlotBlockPlaceLimitFile.BlockPlaceLimitEntry("minecraft:stone", 0, 0)));
            var snapshots = List.of(BlockSnapshot.create(level.dimension(), level, foot), BlockSnapshot.create(level.dimension(), level, foot.east()));
            level.setBlockAndUpdate(foot, Blocks.DIRT.defaultBlockState()); level.setBlockAndUpdate(foot.east(), Blocks.STONE.defaultBlockState());
            var event = new BlockEvent.EntityMultiPlaceEvent(snapshots, Blocks.STONE.defaultBlockState(), player);
            new RegionProtectorEvents().checkBlockPlace(event);
            h.assertTrue(event.isCanceled(), "Secondary position's distinct block limit was ignored");
            // Signed legacy bounds must have a positive volume for scaled limits.
            bounds(protector, new BlockPos(3,0,0), new BlockPos(-2,1,1));
            PlotBlockPlaceLimitFile.list = new ArrayList<>(List.of(new PlotBlockPlaceLimitFile.BlockPlaceLimitEntry("minecraft:stone", 0, 1)));
            level.setBlockAndUpdate(foot, Blocks.STONE.defaultBlockState());
            event = new BlockEvent.EntityMultiPlaceEvent(snapshots, Blocks.STONE.defaultBlockState(), player);
            new RegionProtectorEvents().checkBlockPlace(event);
            h.assertFalse(event.isCanceled(), "Signed legacy bounds produced a negative scaled limit");
            PlotBlockPlaceLimitFile.list = new ArrayList<>(List.of(new PlotBlockPlaceLimitFile.BlockPlaceLimitEntry("minecraft:stone", 1, 0)));
            event = new BlockEvent.EntityMultiPlaceEvent(snapshots, Blocks.STONE.defaultBlockState(), player);
            new RegionProtectorEvents().checkBlockPlace(event);
            h.assertTrue(event.isCanceled(), "Combined placement exceeded the limit without being rejected");
            protector.profile.setType(RegionProfile.Type.RESIDENTIAL); protector.markUpdated();
            level.setBlockAndUpdate(foot.east(), com.ashley.ceconomy.registry.BlockRegistry.TRADING_POST.get().defaultBlockState());
            event = new BlockEvent.EntityMultiPlaceEvent(snapshots, Blocks.STONE.defaultBlockState(), player);
            new RegionProtectorEvents().checkBlockPlace(event);
            h.assertTrue(event.isCanceled(), "Secondary Trading Post bypassed residential restriction");
        } finally {
            PlotBlockPlaceLimitFile.list = originalLimits;
            level.setBlockAndUpdate(foot, Blocks.AIR.defaultBlockState()); level.setBlockAndUpdate(foot.east(), Blocks.AIR.defaultBlockState());
        }
    }
    private static void counting(GameTestHelper h, BlockPos origin) {
        var level = h.getLevel();
        BlockPos start = new BlockPos((origin.getX() >> 4) << 4, 192, (origin.getZ() >> 4) << 4);
        var full = new AABB(Vec3.atLowerCornerOf(start), Vec3.atLowerCornerOf(start.offset(16,16,16)));
        for (BlockPos pos : BlockPos.betweenClosed(start, start.offset(15,15,15))) level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        h.assertValueEqual(PlotBlockCounter.count(level, full, Blocks.STONE, Long.MAX_VALUE), 4096L, "Uniform section count incorrect");
        level.setBlock(start, Blocks.DIRT.defaultBlockState(), 2);
        h.assertValueEqual(PlotBlockCounter.count(level, full, Blocks.STONE, Long.MAX_VALUE), 4095L, "Palette count stale after direct world edit");
        var partial = new AABB(Vec3.atLowerCornerOf(start.offset(3,3,3)), Vec3.atLowerCornerOf(start.offset(7,7,7)));
        h.assertValueEqual(PlotBlockCounter.count(level, partial, Blocks.STONE, Long.MAX_VALUE), 64L, "Partial section counted outside plot");
        level.setBlock(start.offset(4,4,4), Blocks.AIR.defaultBlockState(), 2);
        h.assertValueEqual(PlotBlockCounter.count(level, partial, Blocks.STONE, Long.MAX_VALUE), 63L, "Count stale after block removal");
        h.assertTrue(PlotBlockCounter.count(level, partial, Blocks.STONE, 2) > 2, "Early limit exit undercounted blocks");
        h.assertValueEqual(PlotBlockCounter.count(level, full, Blocks.DIAMOND_BLOCK, 0), 0L, "Absent palette block counted");
        var absent = new BlockPos(28_000_000, 192, 28_000_000);
        h.assertFalse(level.hasChunkAt(absent), "Unloaded count fixture is loaded");
        try { PlotBlockCounter.count(level, new AABB(absent), Blocks.STONE, 1); throw new AssertionError("Unloaded count did not fail closed"); }
        catch (IllegalArgumentException expected) { h.assertTrue(expected.getMessage().contains("Load the whole plot"), "Unloaded count has no useful reason"); }
        h.assertFalse(level.hasChunkAt(absent), "Counting forced an unloaded chunk to load");
        try { PlotBlockCounter.count(level, new AABB(0,0,0,100000,256,100000), Blocks.STONE, 1); throw new AssertionError("Unbounded section scan accepted"); }
        catch (IllegalArgumentException expected) { h.assertTrue(expected.getMessage().contains("too large"), "Oversize count has no useful reason"); }
    }
    private static void expiry(GameTestHelper h, RegionProtectorBlockEntity protector, RentAcceptorBlockEntity rent) {
        var team = RegionTeam.create("review_expiry_" + UUID.randomUUID(), h.makeMockPlayer(GameType.SURVIVAL), null);
        rent.rentType = "Commercial"; rent.refillRentTime(); rent.setResidentTeam(team); protector.checkForRentAcceptors();
        var original = PersistentPlots.ledger().leases;
        int[] scans = {0};
        var measured = new LinkedHashMap<String, PlotLedger.Lease>(original) {
            @Override public Collection<PlotLedger.Lease> values() { scans[0]++; return super.values(); }
        };
        PersistentPlots.ledger().leases = measured;
        try {
            PersistentPlots.expire(); int before = scans[0];
            for (int i=0; i<1000; i++) PersistentPlots.tenant(protector.profile);
            h.assertTrue(scans[0] - before <= 1, "Repeated tenant lookups rescanned the full lease ledger"); // Allow a wall-clock second boundary.
            rent.rentExpirySeconds = PersistentPlots.now(); rent.markUpdated();
            PersistentPlots.expireIfNeeded();
            h.assertTrue(rent.residentTeamID == null, "Same-tick lease mutation did not invalidate expiry check");
            rent.refillRentTime(); rent.setResidentTeam(team); PersistentPlots.expireIfNeeded();
            team.delete();
            h.assertTrue(rent.residentTeamID == null, "Same-tick team deletion did not release rent immediately");
        } finally { PersistentPlots.ledger().leases = new LinkedHashMap<>(measured); }
    }
    private static void feedback(GameTestHelper h, RegionProtectorBlockEntity protector, RentAcceptorBlockEntity rent) {
        var level = h.getLevel(); var pos = protector.getBlockPos(); var operator = new Operator(level, pos);
        bounds(protector, new BlockPos(1,0,1), new BlockPos(1,1,1));
        send(operator, new RegionProtectorPacket("loadplot", pos));
        h.assertTrue(operator.messages.getLast().contains("No saved snapshot"), "Missing snapshot failure not reported");
        protector.profile.setType(RegionProfile.Type.NONE); protector.markUpdated();
        send(operator, new RegionProtectorPacket("saveplot", pos));
        h.assertTrue(operator.messages.getLast().contains("region type"), "Invalid type save failure not reported");
        bounds(protector, new BlockPos(1,0,1), new BlockPos(1,1,1));
        level.setBlockAndUpdate(pos.offset(1,0,1), Blocks.GOLD_BLOCK.defaultBlockState());
        send(operator, new RegionProtectorPacket("saveplot", pos));
        h.assertValueEqual(operator.messages.getLast(), "Plot snapshot saved.", "Save success not reported");
        level.setBlockAndUpdate(pos.offset(1,0,1), Blocks.DIRT.defaultBlockState());
        send(operator, new RegionProtectorPacket("loadplot", pos));
        h.assertValueEqual(operator.messages.getLast(), "Plot snapshot loaded.", "Load success not reported");
        h.assertTrue(level.getBlockState(pos.offset(1,0,1)).is(Blocks.GOLD_BLOCK), "Reported success did not restore snapshot");
        bounds(protector, new BlockPos(1,0,1), new BlockPos(2,1,1));
        send(operator, new RegionProtectorPacket("loadplot", pos));
        h.assertTrue(operator.messages.getLast().contains("snapshot size differs"), "Size mismatch not reported");
        bounds(protector, BlockPos.ZERO, new BlockPos(1,1,1));
        send(operator, new RegionProtectorPacket("saveplot", pos));
        h.assertTrue(operator.messages.getLast().contains("control blocks"), "Control-block snapshot rejection not reported");
        bounds(protector, new BlockPos(1_000_000,0,0), new BlockPos(1,1,1));
        send(operator, new RegionProtectorPacket("saveplot", pos));
        h.assertTrue(operator.messages.getLast().contains("Load every chunk"), "Unloaded snapshot rejection not reported");
        operator.setPos(rent.getBlockPos().getX()+.5, rent.getBlockPos().getY()+.5, rent.getBlockPos().getZ()+.5);
        rent.regionProtector = null;
        send(operator, new RentAcceptorPacket("loadplot", rent.getBlockPos()));
        h.assertTrue(operator.messages.getLast().contains("No Region Protector"), "Unlinked rent load failure not reported");
        bounds(protector, new BlockPos(1,0,1), new BlockPos(1,1,1)); protector.checkForRentAcceptors();
        send(operator, new RentAcceptorPacket("loadplot", rent.getBlockPos()));
        h.assertValueEqual(operator.messages.getLast(), "Plot snapshot loaded.", "Rent menu load success not reported");
    }
    @GameTest(templateNamespace="cplots_review_improvements", template="test_empty", timeoutTicks=400)
    public static void placementCountingExpiryAndFeedback(GameTestHelper h) {
        var level = h.getLevel(); var pos = h.absolutePos(new BlockPos(1,2,1));
        level.setBlockAndUpdate(pos, BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
        level.setBlockAndUpdate(pos.north(), BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        var protector = (RegionProtectorBlockEntity) level.getBlockEntity(pos);
        var rent = (RentAcceptorBlockEntity) level.getBlockEntity(pos.north());
        rent.onLoad(); protector.onLoad();
        placement(h, protector); counting(h, pos); expiry(h, protector, rent); feedback(h, protector, rent);
        h.succeed();
    }
}
