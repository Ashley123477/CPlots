package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.event.CombatLogEvent;
import com.ashley.cplots.file.RentAcceptorTypesFile;
import com.ashley.cplots.packet.*;
import com.ashley.cplots.persistence.*;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.lang.reflect.Proxy;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Sequential regressions in a dedicated synthetic world, never original saves. */
@GameTestHolder("cplots_review_fixes") @PrefixGameTestTemplate(false)
public final class ReviewFixGameTests {
    public static final BlockPos CHECKPOINT = new BlockPos(32008, 110, 32008);
    public static final String LEASE = PlotLedger.key("minecraft:the_nether", 32008, 110, 32007);

    private static final class LogoutPlayer extends Player {
        int penalties;
        LogoutPlayer(ServerLevel level) { super(level, BlockPos.ZERO, 0, new GameProfile(UUID.randomUUID(), "review_logout")); }
        @Override public boolean isSpectator() { return false; }
        @Override public boolean isCreative() { return false; }
        @Override public boolean hurt(DamageSource source, float amount) { penalties++; return true; }
    }
    private static void send(GameTestHelper h, PlotPayload packet, BlockPos position) {
        var level = h.getLevel();
        var operator = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "review_operator"), ClientInformation.createDefault()) {
            @Override public boolean isCreative() { return true; }
            @Override public boolean hasPermissions(int permission) { return true; }
        };
        operator.setPos(position.getX() + .5, position.getY() + .5, position.getZ() + .5);
        var context = (IPayloadContext) Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(), new Class<?>[]{IPayloadContext.class}, (proxy, method, args) -> {
            if (method.getName().equals("player")) return operator;
            if (method.getName().equals("enqueueWork")) { ((Runnable)args[0]).run(); return CompletableFuture.completedFuture(null); }
            throw new UnsupportedOperationException(method.getName());
        });
        if (packet instanceof RentAcceptorPacket rent) rent.handle(() -> new NetworkEvent.Context(context));
        else if (packet instanceof MineGeneratorPacket mine) mine.handle(() -> new NetworkEvent.Context(context));
        else throw new IllegalArgumentException("Unsupported regression packet");
    }
    private static void logout(GameTestHelper h, LogoutPlayer player, boolean permitted) {
        int before = player.penalties;
        new CombatLogEvent().onPlayerLoggedOutEvent(new PlayerEvent.PlayerLoggedOutEvent(player));
        h.assertValueEqual(player.penalties - before, permitted ? 1 : 0, "Logout did not use the effective PvP rule");
    }
    private static void clock(GameTestHelper h, RentAcceptorBlockEntity rent) {
        var ledger = PersistentPlots.ledger();
        ledger.pausedSeconds += 3600; // Synthetic completed maintenance, without waiting an hour.
        rent.refreshSystemTimeSeconds(); rent.maxRentHours = 1; rent.costToFillRentTime = 100;
        rent.rentExpirySeconds = rent.systemTimeSeconds + 1800;
        rent.lastRentDepleteTimeSeconds = rent.systemTimeSeconds - 20; rent.plotResetTimeSeconds = 60;
        rent.markUpdated();
        var view = new RentAcceptorBlockEntity(rent.getBlockPos(), rent.getBlockState());
        view.handleUpdateTag(rent.getUpdateTag(h.getLevel().registryAccess()), h.getLevel().registryAccess());
        view.refreshSystemTimeSeconds();
        h.assertValueEqual(view.systemTimeSeconds, rent.systemTimeSeconds, "Synchronized clock was replaced with local epoch time");
        h.assertValueEqual(view.getRemainingRentSeconds(), 1800, "Maintenance adjustment lost from remaining rent");
        h.assertValueEqual(view.getCostToRefillRentTime(), 50L, "Maintenance adjustment lost from refill quote");
        h.assertValueEqual(view.getTimeUntilPlotReset(), 40, "Maintenance adjustment lost from reset countdown");
        PersistentPlots.pause(true);
        view.handleUpdateTag(rent.getUpdateTag(h.getLevel().registryAccess()), h.getLevel().registryAccess());
        long frozen = view.systemTimeSeconds;
        view.refreshSystemTimeSeconds();
        h.assertValueEqual(view.systemTimeSeconds, frozen, "Paused client clock advanced");
        var restored = new RentAcceptorBlockEntity(rent.getBlockPos(), rent.getBlockState());
        restored.loadWithComponents(view.saveWithoutMetadata(h.getLevel().registryAccess()), h.getLevel().registryAccess());
        h.assertValueEqual(restored.getRemainingRentSeconds(), view.getRemainingRentSeconds(), "Clock state changed on NBT reload");
        PersistentPlots.pause(false);
    }
    private static void geometry(GameTestHelper h, MineGeneratorBlockEntity mine, boolean packets) {
        CompoundTag malformed = mine.saveWithoutMetadata(h.getLevel().registryAccess());
        malformed.putString("RegionSizeX", "broken");
        mine.loadWithComponents(malformed, h.getLevel().registryAccess());
        h.assertFalse(mine.resetMine(), "Malformed mine was active");
        var original = mine.saveWithoutMetadata(h.getLevel().registryAccess());
        h.assertFalse(mine.setGeometry(new BlockPos(1,0,0), new BlockPos(0,3,3), true), "Zero-size repair accepted");
        h.assertFalse(mine.setGeometry(new BlockPos(Integer.MAX_VALUE,0,0), new BlockPos(3,3,3), true), "Overflowing repair accepted");
        h.assertFalse(mine.setGeometry(new BlockPos(1,10000,0), new BlockPos(3,3,3), true), "Out-of-height repair accepted");
        h.assertValueEqual(mine.saveWithoutMetadata(h.getLevel().registryAccess()), original, "Rejected repair partially rewrote preserved data");
        if (packets) send(h, new MineGeneratorPacket("syncregion", mine.getBlockPos(), new BlockPos(1,0,0), new BlockPos(3,3,3), true), mine.getBlockPos());
        else h.assertTrue(mine.setGeometry(new BlockPos(1,0,0), new BlockPos(3,3,3), true), "Valid repair rejected");
        mine.setItem(0, new ItemStack(Items.STONE)); mine.setItem(1, new ItemStack(Items.DIAMOND_ORE));
        h.assertTrue(mine.resetMine(), "Validated repair left mine disabled");
        var saved = mine.saveWithoutMetadata(h.getLevel().registryAccess());
        h.assertTrue(saved.contains("RegionSizeX", net.minecraft.nbt.Tag.TAG_INT), "Save retained malformed geometry");
        var restored = new MineGeneratorBlockEntity(mine.getBlockPos(), mine.getBlockState());
        restored.loadWithComponents(saved, h.getLevel().registryAccess()); restored.setLevel(mine.getLevel());
        h.assertValueEqual(restored.getRegionOffset(), new BlockPos(1,0,0), "Repaired offset lost on reload");
        h.assertValueEqual(restored.getRegionSize(), new BlockPos(3,3,3), "Repaired size lost on reload");
        h.assertTrue(restored.hasOuterLayer() && restored.resetMine(), "Repaired shell or enabled state lost on reload");
    }
    @GameTest(templateNamespace="cplots_review_fixes", template="test_empty", timeoutTicks=400)
    public static void allFiveFixesAndRestartCheckpoint(GameTestHelper h) {
        PersistentPlots.pause(false);
        var level = h.getLevel(); var server = level.getServer();
        BlockPos pos = new BlockPos(1,1,1), rentPos = pos.north();
        h.setBlock(pos, BlockRegistry.REGION_PROTECTOR.get()); h.setBlock(rentPos, BlockRegistry.RENT_ACCEPTOR.get());
        var protector = (RegionProtectorBlockEntity)h.getBlockEntity(pos);
        var rent = (RentAcceptorBlockEntity)h.getBlockEntity(rentPos); rent.onLoad(); protector.onLoad(); protector.checkForRentAcceptors();
        send(h, new RentAcceptorPacket("syncoptions", rent.getBlockPos(), 9000, 100, "residential", "", 60), rent.getBlockPos());
        h.assertValueEqual(rent.maxRentHours, 9000f, "Packet rejected loader-compatible long duration");
        h.assertValueEqual(rent.rentType, "Residential", "Packet did not canonicalize type");
        send(h, new RentAcceptorPacket("syncoptions", rent.getBlockPos(), Float.NaN, 999, "Residential", "", 60), rent.getBlockPos());
        h.assertValueEqual(rent.costToFillRentTime, 100L, "Invalid duration partially updated terms");
        clock(h, rent);
        var owner = new LogoutPlayer(level); var outsider = new LogoutPlayer(level);
        var point = h.absolutePos(pos.east());
        owner.setPos(point.getX()+.5, point.getY(), point.getZ()+.5); outsider.setPos(owner.position());
        var team = RegionTeam.create("review_fixes_" + UUID.randomUUID(), owner, null);
        rent.refillRentTime(); rent.setResidentTeam(team);
        protector.profile.setOffset(new Location(level,1,0,0)); protector.profile.setSize(new Location(level,3,1,1));
        protector.profile.setPriority(500000); protector.profile.getRuleSet().ruleSets[5] = RegionRuleSet.RuleOverrideType.ALLOW; protector.markUpdated();
        boolean previousLogging = com.ashley.cplots.config.CPlotsConfig.COMMON.enablePVPLoggingDeath.get();
        com.ashley.cplots.config.CPlotsConfig.COMMON.enablePVPLoggingDeath.set(true);
        try {
            rent.regionRuleSetOverride.ruleSets[5] = RegionRuleSet.RuleOverrideType.PREVENT; rent.markUpdated();
            logout(h, owner, false); logout(h, outsider, true);
            h.assertFalse(RegionHelper.allowsPvp(outsider, owner), "Victim tenant override did not prevent PvP");
            h.assertFalse(RegionHelper.allowsPvp(owner, outsider), "Attacker tenant override did not prevent PvP");
            rent.regionRuleSetOverride.ruleSets[5] = RegionRuleSet.RuleOverrideType.ALLOW; rent.markUpdated();
            protector.profile.getRuleSet().ruleSets[5] = RegionRuleSet.RuleOverrideType.PREVENT; protector.markUpdated();
            logout(h, owner, true); logout(h, outsider, false);
            rent.regionRuleSetOverride.ruleSets[5] = RegionRuleSet.RuleOverrideType.OFF; rent.markUpdated();
            protector.profile.getRuleSet().ruleSets[5] = RegionRuleSet.RuleOverrideType.ALLOW; protector.markUpdated();
            h.setBlock(pos.south(2), BlockRegistry.REGION_PROTECTOR.get());
            var tie = (RegionProtectorBlockEntity)h.getBlockEntity(pos.south(2)); tie.onLoad();
            tie.profile.setOffset(new Location(level,1,0,-2)); tie.profile.setSize(new Location(level,3,1,1));
            tie.profile.setPriority(500000); tie.profile.getRuleSet().ruleSets[5] = RegionRuleSet.RuleOverrideType.ALLOW; tie.markUpdated();
            var oldChoice = RegionHelper.getPrioritizedRegionProfile(new Location(owner),5);
            var other = oldChoice == protector.profile ? tie.profile : protector.profile;
            other.getRuleSet().ruleSets[5] = RegionRuleSet.RuleOverrideType.PREVENT;
            protector.markUpdated(); tie.markUpdated();
            logout(h, owner, false); logout(h, outsider, false);
            h.assertFalse(RegionHelper.allowsPvp(owner, outsider), "Equal-priority PREVENT did not win");
            h.setBlock(pos.south(2), Blocks.AIR);
            protector.profile.getRuleSet().ruleSets[5] = RegionRuleSet.RuleOverrideType.ALLOW; protector.markUpdated();
            h.assertTrue(RegionHelper.allowsPvp(owner, outsider), "Both ALLOW endpoints rejected");
            outsider.setPos(owner.getX()+100, owner.getY(), owner.getZ());
            logout(h, outsider, false);
            h.assertFalse(RegionHelper.allowsPvp(owner, outsider), "Undefined victim endpoint allowed PvP");
            h.assertFalse(RegionHelper.allowsPvp(outsider, owner), "Undefined attacker endpoint allowed PvP");
        } finally { com.ashley.cplots.config.CPlotsConfig.COMMON.enablePVPLoggingDeath.set(previousLogging); }
        h.setBlock(pos, Blocks.AIR); h.setBlock(rentPos, Blocks.AIR);
        h.setBlock(pos.south(4), BlockRegistry.MINE_GENERATOR.get());
        geometry(h, (MineGeneratorBlockEntity)h.getBlockEntity(pos.south(4)), true);

        var nether = server.getLevel(Level.NETHER); nether.getChunkAt(CHECKPOINT);
        nether.setBlock(CHECKPOINT.north(), BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState(), 3);
        var remote = (RentAcceptorBlockEntity)nether.getBlockEntity(CHECKPOINT.north()); remote.onLoad();
        remote.rentType = "residential"; remote.maxRentHours = 9000; remote.refillRentTime(); remote.setResidentTeam(team);
        remote.addRentTime(120); // Keep paid administration above the refill cap through save/load.
        long expiry = remote.rentExpirySeconds; UUID tenancy = PersistentPlots.ledger().leases.get(LEASE).tenancyId;
        nether.setBlock(CHECKPOINT, BlockRegistry.MINE_GENERATOR.get().defaultBlockState(), 3);
        var remoteMine = (MineGeneratorBlockEntity)nether.getBlockEntity(CHECKPOINT);
        geometry(h, remoteMine, false);
        // Legacy/imported spellings count with the same configured type, in other dimensions too.
        for (var dim : new Level[]{level, server.getLevel(Level.END)}) {
            BlockPos extra = new BlockPos(32008,100,32008); dim.getChunkAt(extra);
            dim.setBlock(extra, BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState(), 3);
            var more = (RentAcceptorBlockEntity)dim.getBlockEntity(extra); more.onLoad();
            more.rentType = "RESIDENTIAL"; more.refillRentTime(); more.setResidentTeam(team);
        }
        h.assertValueEqual(PersistentPlots.ledger().count(team.getId(), "Residential"), 3, "Case variants did not count across dimensions");
        h.assertValueEqual(RentAcceptorTypesFile.getLimit("residential"), 3, "Case variant used fallback limit");
        h.setBlock(rentPos, BlockRegistry.RENT_ACCEPTOR.get());
        var candidate = (RentAcceptorBlockEntity)h.getBlockEntity(rentPos); candidate.onLoad(); candidate.rentType = "rEsIdEnTiAl";
        h.assertValueEqual(RentPayments.pay(owner, candidate), "Your team has reached the limit for this rent type.", "Capitalization bypassed rental rejection");
        PersistentPlots.save(); PersistentPlots.start(server);
        var restored = PersistentPlots.ledger().leases.get(LEASE);
        h.assertValueEqual(restored.hours, 9000f, "Restart changed accepted long duration");
        h.assertValueEqual(restored.expires, expiry, "Restart shortened paid rent");
        h.assertValueEqual(restored.tenancyId, tenancy, "Restart changed ownership provenance");
        remote.onLoad();
        h.assertValueEqual(RentPayments.pay(owner, remote), "Rent is already at or above the normal payment cap.", "Over-cap renewal was not rejected");
        PersistentPlots.pause(true);
        server.saveEverything(true,true,true); nether.unload(nether.getChunkAt(CHECKPOINT));
        h.succeed();
    }
}
