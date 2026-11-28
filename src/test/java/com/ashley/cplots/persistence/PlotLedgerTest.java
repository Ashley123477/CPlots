package com.ashley.cplots.persistence;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;

class PlotLedgerTest {
    private final UUID team=UUID.randomUUID();
    private PlotLedger.Lease lease(PlotLedger ledger,String dim,int x,long expiry) {
        var l=new PlotLedger.Lease(); l.dimension=dim; l.x=x; l.type="Residential"; l.tenant=team;
        l.expires=expiry; l.reset=false; l.autoReset=true; ledger.leases.put(l.key(),l); return l;
    }
    private PlotLedger restart(PlotLedger ledger) { return new Gson().fromJson(new Gson().toJson(ledger),PlotLedger.class); }
    @Test void offlineExpiryReleasesOwnershipAtDeadlineWithoutGrace() {
        var ledger=new PlotLedger(); var l=lease(ledger,"minecraft:overworld",1,1000);
        ledger=restart(ledger);
        assertFalse(ledger.expire(999,id->true)); assertEquals(1,ledger.count(team,"residential"));
        assertTrue(ledger.expire(1000,id->true)); assertEquals(0,ledger.count(team,"Residential"));
        assertNull(ledger.leases.get(l.key()).tenant); assertEquals(1000,ledger.leases.get(l.key()).resetSince);
    }
    @Test void maintenanceSurvivesRestartAndFreezesExpiryAndResetDelayAcrossDimensions() {
        var ledger=new PlotLedger(); var occupied=lease(ledger,"minecraft:the_nether",5,1100);
        var vacant=lease(ledger,"minecraft:overworld",2,980); vacant.tenant=null; vacant.resetSince=980;
        assertTrue(ledger.pause(1000)); ledger=restart(ledger);
        assertEquals(1000,ledger.now(5000)); assertFalse(ledger.expire(5000,id->true));
        assertEquals(20,ledger.now(5000)-ledger.leases.get(vacant.key()).resetSince);
        assertTrue(ledger.resume(5000)); assertEquals(1000,ledger.now(5000));
        assertFalse(ledger.expire(5099,id->true)); assertTrue(ledger.expire(5100,id->true));
        assertNull(ledger.leases.get(occupied.key()).tenant);
    }
    @Test void repeatedMaintenanceDoesNotAccumulateRunningTime() {
        var ledger=new PlotLedger(); assertTrue(ledger.pause(100)); assertFalse(ledger.pause(200));
        assertTrue(ledger.resume(300)); assertFalse(ledger.resume(400));
        ledger.pause(500); ledger.resume(700); assertEquals(400,ledger.now(800));
    }
    @Test void allDimensionAdditionsIncludeUnloadedOccupiedPlotsAndExceedNormalCap() {
        var ledger=new PlotLedger(); var a=lease(ledger,"minecraft:overworld",0,1000);
        var b=lease(ledger,"minecraft:the_end",0,1000); var empty=lease(ledger,"minecraft:overworld",1,1000); empty.tenant=null;
        assertEquals(2,ledger.addTimeToAll(7200)); ledger=restart(ledger);
        assertEquals(8200,ledger.leases.get(a.key()).expires); assertEquals(8200,ledger.leases.get(b.key()).expires);
        assertEquals(1000,ledger.leases.get(empty.key()).expires);
        assertEquals(1,ledger.addTime(b.key(),600)); assertEquals(8800,ledger.leases.get(b.key()).expires);
    }
    @Test void invalidAndOverflowingAdditionDoesNotPartiallyChangeLeases() {
        var ledger=new PlotLedger(); var a=lease(ledger,"minecraft:overworld",1,1000);
        lease(ledger,"minecraft:overworld",2,Long.MAX_VALUE);
        assertThrows(ArithmeticException.class,()->ledger.addTimeToAll(60)); assertEquals(1000,a.expires);
        assertThrows(IllegalArgumentException.class,()->ledger.addTimeToAll(0));
    }
    @Test void deletedTeamReleasesLeaseAndRepeatRentalChangesCounts() {
        var ledger=new PlotLedger(); var l=lease(ledger,"minecraft:overworld",0,9000);
        assertTrue(ledger.expire(1000,id->false)); assertEquals(0,ledger.count(team,"Residential"));
        var next=UUID.randomUUID(); l.tenant=next; l.expires=2000;
        ledger=restart(ledger); assertEquals(0,ledger.count(team,"Residential")); assertEquals(1,ledger.count(next,"Residential"));
    }
    @Test void pvpRequiresExplicitAllowAtBothEndpoints() {
        for(byte source=0;source<3;source++) for(byte target=0;target<3;target++)
            assertEquals(source==1 && target==1,PlotLedger.pvpAllowed(source,target));
    }
    @Test void legacyVacancyDoesNotInventSecurityReleaseFromResetOrDeadline() {
        var ledger=new Gson().fromJson("{\"version\":1,\"leases\":{\"minecraft:overworld@0,0,0\":{\"dimension\":\"minecraft:overworld\",\"reset\":true,\"resetSince\":12,\"expires\":1}}}",PlotLedger.class);
        assertFalse(ledger.expire(1000,id->true));
        var vacant=restart(ledger).leases.get("minecraft:overworld@0,0,0");
        assertNull(vacant.tenancyId); assertFalse(vacant.securityReleased);
        assertTrue(ledger.endedTenancies.isEmpty());
    }
    @Test void securityProvenanceSurvivesRestartAndSameTeamRepeatRentalGetsNewIdentity() {
        var ledger=new PlotLedger(); var l=lease(ledger,"minecraft:the_nether",1,1000);
        l.beginTenancy(); UUID first=l.tenancyId;
        ledger=restart(ledger); l=ledger.leases.get(l.key());
        assertEquals(first,l.tenancyId); assertFalse(l.securityReleased);
        ledger.expire(1000,id->true); ledger=restart(ledger); l=ledger.leases.get(l.key());
        assertNull(l.tenant); assertTrue(l.securityReleased); assertEquals(first,l.tenancyId);
        assertTrue(ledger.endedTenancies.contains(first));
        l.tenant=team; l.beginTenancy();
        assertNotEquals(first,l.tenancyId); assertFalse(l.securityReleased);
        l.releaseSecurity(); ledger.endedTenancies.add(l.tenancyId);
        var saved=restart(ledger); assertEquals(2,saved.endedTenancies.size());
    }
    @Test void regionAndTenantOverridesPersistWithoutBlockEntities() {
        var ledger=new PlotLedger(); var l=lease(ledger,"minecraft:the_nether",1,9000); l.overrides[2]=1;
        var region=new PlotLedger.Region(); region.dimension="minecraft:the_nether"; region.x=2; region.global=true;
        region.rules[5]=2; region.priority=20; region.leaseKey=l.key(); ledger.regions.put(region.key(),region);
        ledger=restart(ledger);
        assertTrue(ledger.regions.get(region.key()).global); assertEquals(2,ledger.regions.get(region.key()).rules[5]);
        assertEquals(1,ledger.leases.get(l.key()).overrides[2]);
        assertNotEquals(region.key(),PlotLedger.key("minecraft:overworld",2,0,0));
    }
}
