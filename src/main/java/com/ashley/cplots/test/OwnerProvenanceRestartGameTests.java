package com.ashley.cplots.test;

import com.ashley.ceconomy.api.security.*;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.compat.EconomyPlots;
import com.ashley.cplots.persistence.*;
import com.ashley.cplots.team.RegionTeam;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("cplots_owners_restart") @PrefixGameTestTemplate(false)
public final class OwnerProvenanceRestartGameTests {
    @GameTest(templateNamespace="cplots_owners_restart",template="test_empty",timeoutTicks=400)
    public static void ownersAndReleasedSecuritySurvivePreviousJvm(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(Level.NETHER);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var subsequent=RegionTeam.create("subsequent_provenance_"+UUID.randomUUID(),player,null);
        for(int state=0;state<6;state++) {
            var pos=OwnerProvenanceGameTests.origin(state);
            OwnerProvenanceGameTests.check(h,level,state);
            OwnerProvenanceGameTests.unloadReload(h,level,state);
            var rent=(RentAcceptorBlockEntity)level.getBlockEntity(pos.north()); rent.onLoad();
            var protector=(RegionProtectorBlockEntity)level.getBlockEntity(pos); protector.onLoad(); protector.checkForRentAcceptors();
            var previous=PersistentPlots.ledger().leases.get(PersistentPlots.key(level,pos.north())).tenancyId;
            if(state==2) rent.emptyRentTime();
            rent.refillRentTime(); rent.setResidentTeam(subsequent);
            var next=PersistentPlots.ledger().leases.get(PersistentPlots.key(level,pos.north())).tenancyId;
            h.assertTrue(next!=null && !next.equals(previous),"Repeat rental reused provenance");
            for(int i=1;i<=5;i++) {
                var block=level.getBlockEntity(pos.east(i)); EconomyPlots.synchronize(block);
                h.assertTrue(Objects.equals(((ISecuredBlock)block).getSecurityProfile().getOwnerID(),subsequent.getOwnerUUID()),"Subsequent tenant did not inherit block");
                h.assertTrue(SecurityHelper.canAccess(player,(ISecuredBlock)block,SecurityAction.CONFIGURE),"Subsequent tenant cannot configure block");
            }
            var chunk=level.getChunkAt(pos);
            var saved=chunk.getBlockEntities().values().stream().map(b -> b.saveWithFullMetadata(level.registryAccess())).toList();
            level.getServer().saveEverything(true,true,true); level.unload(chunk);
            PersistentPlots.start(level.getServer());
            // Terminate while all five economy blocks are unloaded, then reload them.
            var lease=PersistentPlots.ledger().leases.get(PersistentPlots.key(level,pos.north()));
            lease.expires=PersistentPlots.now(); PersistentPlots.expire();
            for(var tag:saved) {
                var blockPos=new net.minecraft.core.BlockPos(tag.getInt("x"),tag.getInt("y"),tag.getInt("z"));
                var restored=net.minecraft.world.level.block.entity.BlockEntity.loadStatic(blockPos,level.getBlockState(blockPos),tag,level.registryAccess());
                level.setBlockEntity(restored); restored.onLoad();
            }
            for(int i=1;i<=5;i++) {
                var block=level.getBlockEntity(pos.east(i)); EconomyPlots.synchronize(block);
                h.assertTrue(((ISecuredBlock)block).getSecurityProfile().getOwnerID()==null,"Unloaded expiry retained tenant owner");
                h.assertTrue(SecurityHelper.canAccess(player,(ISecuredBlock)block,SecurityAction.USE),"Released block not unlocked");
                // Reconciliation must be one-time, preserving unrelated ownership acquired after release.
                ((ISecuredBlock)block).setSecurityOwner(OwnerProvenanceGameTests.VERIFIED,"later_local_owner");
                EconomyPlots.synchronize(block);
                h.assertValueEqual(((ISecuredBlock)block).getSecurityProfile().getOwnerName(),"later_local_owner","Repeated vacancy wiped later local ownership");
            }
            OwnerProvenanceGameTests.unloadRestore(h,level,state);
            for(int i=1;i<=5;i++) {
                var block=level.getBlockEntity(pos.east(i)); EconomyPlots.synchronize(block);
                h.assertValueEqual(((ISecuredBlock)block).getSecurityProfile().getOwnerName(),"later_local_owner","Restart replayed completed security release");
            }
        }
        h.succeed();
    }
}
