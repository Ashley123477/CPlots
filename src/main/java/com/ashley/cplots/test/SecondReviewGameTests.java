package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.*;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.command.TeamCommands;
import com.ashley.cplots.event.CombatLogEvent;
import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.persistence.PersistentPlots;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("cplots_second_review") @PrefixGameTestTemplate(false)
public final class SecondReviewGameTests {
    public static final BlockPos CHECKPOINT = new BlockPos(42000,110,42000);
    private static final class Actor extends ServerPlayer {
        final List<String> messages = new ArrayList<>();
        Actor(ServerLevel level, String name) {
            super(level.getServer(), level, new GameProfile(UUID.randomUUID(), name), ClientInformation.createDefault());
        }
        @Override public void sendSystemMessage(Component message) { messages.add(message.getString()); }
    }
    private static final class LogoutPlayer extends Player {
        int penalties; boolean creative, spectator;
        LogoutPlayer(ServerLevel level) { super(level, BlockPos.ZERO, 0, new GameProfile(UUID.randomUUID(), "policy_test")); }
        @Override public boolean isCreative() { return creative; }
        @Override public boolean isSpectator() { return spectator; }
        @Override public boolean hurt(DamageSource source, float amount) { penalties++; return true; }
    }
    private static final class ShellProbe extends MineGeneratorBlockEntity {
        int shellReads;
        ShellProbe(BlockPos pos) { super(pos, BlockRegistry.MINE_GENERATOR.get().defaultBlockState()); }
        @Override public ItemStack getItem(int slot) { if (slot == 0) shellReads++; return super.getItem(slot); }
    }
    private static void policy(GameTestHelper h, LogoutPlayer player, boolean expected) {
        h.assertTrue(CombatLogEvent.penalizesLogout(player) == expected, "Warning policy does not match effective PvP rules");
        int before = player.penalties;
        new CombatLogEvent().onPlayerLoggedOutEvent(new PlayerEvent.PlayerLoggedOutEvent(player));
        h.assertValueEqual(player.penalties - before, expected ? 1 : 0, "Logout penalty differs from its warning policy");
    }
    private static void pvp(GameTestHelper h, BlockPos pos) {
        var level = h.getLevel();
        level.setBlockAndUpdate(pos, BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
        level.setBlockAndUpdate(pos.north(), BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        var protector = (RegionProtectorBlockEntity)level.getBlockEntity(pos);
        var rent = (RentAcceptorBlockEntity)level.getBlockEntity(pos.north());
        rent.onLoad(); protector.onLoad(); protector.checkForRentAcceptors();
        protector.profile.setOffset(new Location(level,1,0,0)); protector.profile.setSize(new Location(level,2,2,2));
        protector.profile.getRuleSet().ruleSets[5] = RegionRuleSet.RuleOverrideType.ALLOW; protector.markUpdated();
        var player = new LogoutPlayer(level); player.setPos(pos.getX()+1.5,pos.getY()+.5,pos.getZ()+.5);
        var team = RegionTeam.create("pvp_"+UUID.randomUUID(),player,null);
        rent.refillRentTime(); rent.setResidentTeam(team);
        policy(h,player,true);
        rent.regionRuleSetOverride.ruleSets[5] = RegionRuleSet.RuleOverrideType.PREVENT; rent.markUpdated(); policy(h,player,false);
        protector.profile.getRuleSet().ruleSets[5] = RegionRuleSet.RuleOverrideType.PREVENT; protector.markUpdated();
        rent.regionRuleSetOverride.ruleSets[5] = RegionRuleSet.RuleOverrideType.ALLOW; rent.markUpdated(); policy(h,player,true);
        var highPos = pos.south(4);
        level.setBlockAndUpdate(highPos, BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
        var high = (RegionProtectorBlockEntity)level.getBlockEntity(highPos); high.onLoad();
        high.profile.setOffset(new Location(level,1,0,-4)); high.profile.setSize(new Location(level,2,2,2));
        high.profile.setPriority(100); high.profile.getRuleSet().ruleSets[5] = RegionRuleSet.RuleOverrideType.PREVENT; high.markUpdated();
        policy(h,player,false); level.setBlockAndUpdate(highPos,Blocks.AIR.defaultBlockState());
        protector.setRemoved(); policy(h,player,true); protector.clearRemoved(); protector.onLoad();
        player.creative = true; policy(h,player,false); player.creative = false;
        player.spectator = true; policy(h,player,false); player.spectator = false;
        var enabled = com.ashley.cplots.config.CPlotsConfig.COMMON.enablePVPLoggingDeath;
        boolean previous = enabled.get();
        try { enabled.set(false); policy(h,player,false); } finally { enabled.set(previous); }
        team.delete(); level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState()); level.setBlockAndUpdate(pos.north(),Blocks.AIR.defaultBlockState());
    }
    private static void teams(GameTestHelper h, BlockPos rentPos) throws Exception {
        var level = h.getLevel();
        Actor first = new Actor(level,"local_owner"), second = new Actor(level,"local_member"), outsider = new Actor(level,"local_other");
        String nameA = "a"+UUID.randomUUID().toString().substring(0,8), nameB = "b"+UUID.randomUUID().toString().substring(0,8);
        var alpha = RegionTeam.create(nameA,first,null); alpha.addMember(second);
        var beta = RegionTeam.create(nameB,outsider,null);
        // Explicit fixture registration exercises fallback commands while CEconomy's mandatory FTB libraries remain installed.
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        dispatcher.register(Commands.literal("cplots").then(TeamCommands.team()));
        dispatcher.execute("cplots team rename "+nameB.toUpperCase(Locale.ROOT),first.createCommandSourceStack());
        h.assertValueEqual(alpha.getName(),nameA,"Duplicate rename changed the team");
        h.assertTrue(first.messages.getLast().contains("already exists"),"Duplicate rename did not explain rejection");
        dispatcher.execute("cplots team rename "+nameA.toUpperCase(Locale.ROOT),first.createCommandSourceStack());
        h.assertValueEqual(alpha.getName(),nameA.toUpperCase(Locale.ROOT),"Case-only rename of own team was rejected");
        level.setBlockAndUpdate(rentPos,BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        var rent = (RentAcceptorBlockEntity)level.getBlockEntity(rentPos); rent.onLoad(); rent.rentType="Residential";
        rent.refillRentTime(); rent.setResidentTeam(alpha);
        dispatcher.execute("cplots team leave",first.createCommandSourceStack());
        h.assertTrue(RegionTeamsFile.teams.contains(alpha),"Team with remaining members was deleted");
        h.assertValueEqual(alpha.getOwnerUUID(),second.getUUID(),"Remaining member did not become owner");
        h.assertTrue(rent.residentTeamID != null,"Owner departure ended a live team's lease");
        dispatcher.execute("cplots team leave",second.createCommandSourceStack());
        h.assertFalse(RegionTeamsFile.teams.contains(alpha),"Last member left an orphan team");
        h.assertTrue(rent.residentTeamID == null,"Orphaned team's lease was not released immediately");
        h.assertTrue(PersistentPlots.ledger().leases.get(PersistentPlots.key(level,rentPos)).securityReleased,"Last-member departure did not release security provenance");
        RegionTeamsFile.init();
        h.assertTrue(RegionTeamsFile.teams.stream().noneMatch(team -> team.getId().equals(alpha.getId())),"Deleted empty team returned on disk reload");
        var restoredBeta = RegionTeamHelper.getTeam(beta.getId());
        h.assertTrue(restoredBeta != null,"Unrelated team was lost"); restoredBeta.delete();
        level.setBlockAndUpdate(rentPos,Blocks.AIR.defaultBlockState());
    }
    private static void retries(GameTestHelper h, BlockPos pos) {
        var level = h.getLevel(); var mine = new ShellProbe(pos); mine.setLevel(level);
        for(int x=pos.getX()>>4;x<=(pos.getX()+3)>>4;x++) for(int z=pos.getZ()>>4;z<=(pos.getZ()+2)>>4;z++) level.getChunk(x,z);
        mine.setGeometry(new BlockPos(1,0,0),new BlockPos(3,3,3),true); mine.setItem(1,new ItemStack(Items.STONE));
        var tag = mine.saveWithoutMetadata(level.registryAccess()); tag.putInt("Time",0); mine.loadWithComponents(tag,level.registryAccess());
        mine.shellReads=0;
        for(int n=0;n<40;n++) MineGeneratorBlockEntity.tick(level,pos,mine.getBlockState(),mine);
        h.assertValueEqual(mine.shellReads,1,"Failed shell resets were retried without backoff");
        h.assertValueEqual(mine.getRemainingTimeToFill(),0,"Retry delay changed the pending reset deadline");
        mine.setItem(0,new ItemStack(Items.GOLD_BLOCK));
        h.assertTrue(mine.resetMine(),"Repaired shell could not be reset explicitly during retry delay");
        h.assertTrue(level.getBlockState(pos.east()).is(Blocks.GOLD_BLOCK),"Shell repair failed to generate boundary");
    }
    private static void checkpoint(GameTestHelper h) {
        var level=h.getLevel(); var pos=CHECKPOINT;
        level.getChunk(pos); level.setBlockAndUpdate(pos,BlockRegistry.MINE_GENERATOR.get().defaultBlockState());
        var mine=(MineGeneratorBlockEntity)level.getBlockEntity(pos); mine.onLoad();
        mine.setGeometry(new BlockPos(1,0,1),new BlockPos(16,16,16),false); mine.setItem(0,new ItemStack(Items.DIAMOND_BLOCK,7));
        var start=pos.offset(1,0,1); var end=start.offset(15,15,15);
        for(int x=start.getX()>>4;x<=end.getX()>>4;x++) for(int z=start.getZ()>>4;z<=end.getZ()>>4;z++) level.getChunk(x,z);
        for(BlockPos cell:BlockPos.betweenClosed(start,end)) level.setBlock(cell,Blocks.DIRT.defaultBlockState(),2);
        h.assertTrue(mine.resetMine(),"Restart checkpoint reset was rejected");
        mine.processWork(31);
        h.assertTrue(level.getBlockState(start).is(Blocks.DIAMOND_BLOCK) && level.getBlockState(end).is(Blocks.DIRT),"Checkpoint was not partial");
        MineRegions.remove(mine); // Freeze this synthetic checkpoint before shutdown, as an unloaded scheduler entry would be.
        mine.setChanged(); level.getServer().saveEverything(false,true,true);
    }
    @GameTest(templateNamespace="cplots_second_review",template="test_empty",timeoutTicks=400)
    public static void effectiveWarningsFallbackTeamsAndBudgetedMines(GameTestHelper h) throws Exception {
        var level = h.getLevel(); var origin = h.absolutePos(new BlockPos(1,2,1));
        pvp(h,origin); teams(h,origin.north()); retries(h,origin.east(8));
        var pos = h.absolutePos(new BlockPos(1,160,1));
        level.setBlockAndUpdate(pos,BlockRegistry.MINE_GENERATOR.get().defaultBlockState());
        var mine = (MineGeneratorBlockEntity)level.getBlockEntity(pos); mine.onLoad();
        mine.setGeometry(new BlockPos(1,0,1),new BlockPos(32,16,32),false);
        mine.setItem(0,new ItemStack(Items.STONE,7));
        var start = pos.offset(1,0,1); var end = start.offset(31,15,31);
        for(int x=start.getX()>>4;x<=end.getX()>>4;x++) for(int z=start.getZ()>>4;z<=end.getZ()>>4;z++) level.getChunk(x,z);
        for(BlockPos cell : BlockPos.betweenClosed(start,end)) level.setBlock(cell,Blocks.DIRT.defaultBlockState(),2);
        h.assertTrue(mine.resetMine(),"Valid large mine reset was not queued");
        h.assertTrue(level.getBlockState(start).is(Blocks.DIRT),"Large reset performed synchronous block work");
        h.assertValueEqual(mine.processWork(37),37,"Mine exceeded or ignored its work allowance");
        h.assertTrue(level.getBlockState(start).is(Blocks.STONE) && level.getBlockState(end).is(Blocks.DIRT),"Bounded slice did not preserve unfinished cells");
        var pending = mine.saveWithoutMetadata(level.registryAccess());
        h.assertValueEqual(pending.getInt("Time"),0,"Interrupted reset was not saved as pending");
        mine.loadWithComponents(pending,level.registryAccess());
        MineGeneratorBlockEntity.tick(level,pos,mine.getBlockState(),mine);
        var secondPos = pos.east(64);
        level.setBlockAndUpdate(secondPos,BlockRegistry.MINE_GENERATOR.get().defaultBlockState());
        var second = (MineGeneratorBlockEntity)level.getBlockEntity(secondPos); second.onLoad();
        second.setGeometry(new BlockPos(1,0,1),new BlockPos(16,16,32),false); second.setItem(0,new ItemStack(Items.GOLD_BLOCK));
        var secondStart = secondPos.offset(1,0,1); var secondEnd = secondStart.offset(15,15,31);
        for(int x=secondStart.getX()>>4;x<=secondEnd.getX()>>4;x++) for(int z=secondStart.getZ()>>4;z<=secondEnd.getZ()>>4;z++) level.getChunk(x,z);
        for(BlockPos cell : BlockPos.betweenClosed(secondStart,secondEnd)) level.setBlock(cell,Blocks.DIRT.defaultBlockState(),2);
        h.assertTrue(second.resetMine(),"Second mine reset was not queued");
        int used = MineRegions.processWork(level.getServer());
        h.assertTrue(used > 0 && used <= MineRegions.WORK_PER_TICK,"Scheduler exceeded the shared tick budget");
        h.assertTrue(level.getBlockState(end).is(Blocks.DIRT),"Large reset completed beyond the shared tick budget");
        h.assertTrue(level.getBlockState(secondEnd).is(Blocks.DIRT),"Each mine received a separate full server budget");
        h.runAfterDelay(6,()->{
            h.assertTrue(level.getBlockState(end).is(Blocks.STONE),"Queued reset did not complete on subsequent server ticks");
            h.assertTrue(level.getBlockState(secondEnd).is(Blocks.GOLD_BLOCK),"Round-robin scheduler starved the second mine");
            h.assertValueEqual(mine.getItem(0).getCount(),7,"Background regeneration consumed its palette");
            h.assertTrue(mine.getRemainingTimeToFill()>0,"Completed reset did not restart its countdown");
            // Fresh scans also use the scheduler and eventually report the edited volume.
            for(BlockPos cell : BlockPos.betweenClosed(start,end)) level.setBlock(cell,Blocks.AIR.defaultBlockState(),2);
            mine.getFillPercentage();
            h.runAfterDelay(6,()->{
                h.assertValueEqual(mine.getFillPercentage(),0.0,"Background fill scan did not observe emptied mine");
                h.assertTrue(mine.getRemainingTimeToFill()<=com.ashley.cplots.config.CPlotsConfig.COMMON.lowFillWarningTime.get()*20L,"Low fill did not shorten the countdown");
                checkpoint(h);
                h.succeed();
            });
        });
    }
}
