package com.ashley.cplots.client;

import com.google.gson.JsonParser;
import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

class PlotBoundaryTest {
    @Test void regionEditsUpdateWorldBoundsAndKeepColorPrecedence() {
        var profile = new RegionProfile(null, new Location(null, 300, 64, 500));
        profile.setOffset(new Location(null, -300, -4, -600));
        profile.setSize(new Location(null, 400, 20, 700));
        assertEquals(new AABB(0,60,-100,400,80,600), profile.getRegion());
        profile.setOffset(new Location(null, -310, 2, -620));
        profile.setSize(new Location(null, 100, 10, 200));
        assertEquals(new AABB(-10,66,-120,90,76,80), profile.getRegion());
        assertEquals(new Vec3(1,1,1),RegionProtectorRender.determineColor(profile));
        profile.setType(RegionProfile.Type.RESIDENTIAL);
        assertEquals(new Vec3(0,1,0),RegionProtectorRender.determineColor(profile));
        profile.setType(RegionProfile.Type.COMMERCIAL);
        assertEquals(new Vec3(0,0,1),RegionProtectorRender.determineColor(profile));
        profile.getRuleSet().ruleSets[5]=RegionRuleSet.RuleOverrideType.ALLOW;
        assertEquals(new Vec3(1,0,0),RegionProtectorRender.determineColor(profile));
    }
    private static Frustum frustum(float yaw, Vec3 camera) {
        var frustum = new Frustum(new Matrix4f().rotateY(yaw),
                new Matrix4f().perspective((float)Math.toRadians(70), 16f/9, .05f, 1024));
        frustum.prepare(camera.x, camera.y, camera.z);
        return frustum;
    }
    @Test void rotationsKeepVisibleLargeRegionWithProtectorBehindCamera() {
        Vec3 camera = new Vec3(0,64,0);
        AABB protector = new AABB(-1,63,300,0,64,301);
        AABB region = new AABB(-100,60,-100,100,70,301);
        for (int angle=0; angle<360; angle+=5) {
            Frustum view=frustum((float)Math.toRadians(angle),camera);
            assertTrue(view.isVisible(region), "Region disappeared at yaw " + angle);
            assertTrue(BoundaryVisibility.withinDistance(region,camera,1));
        }
        assertFalse(frustum(0,camera).isVisible(protector));
        assertFalse(BoundaryVisibility.withinDistance(protector,camera,1));
        assertTrue(frustum(0,camera).isVisible(region));
        assertFalse(frustum(0,camera).isVisible(new AABB(-1,63,10,1,65,20)));
    }
    @Test void exactDistanceLimitsAndRenderDistanceCap() {
        AABB region = new AABB(32,60,-1,1000,70,1);
        Vec3 camera = new Vec3(0,64,0);
        assertTrue(BoundaryVisibility.withinDistance(region,camera,2));
        assertFalse(BoundaryVisibility.withinDistance(region,camera,1));
        assertFalse(BoundaryVisibility.withinDistance(region,new Vec3(-.01,64,0),2));
        assertTrue(BoundaryVisibility.withinDistance(region,new Vec3(500,64,0),1));
        assertFalse(BoundaryVisibility.withinDistance(region,new Vec3(32,103,0),2));
        assertEquals(12,BoundaryVisibility.distanceChunks(0,12));
        assertEquals(3,BoundaryVisibility.distanceChunks(3,12));
        assertEquals(12,BoundaryVisibility.distanceChunks(32,12));
        assertEquals(2,BoundaryVisibility.distanceChunks(3,2));
    }
    @Test void togglesAndPlayerRules() {
        assertTrue(BoundaryVisibility.enabled(true,true,true));
        assertFalse(BoundaryVisibility.enabled(false,true,true));
        assertFalse(BoundaryVisibility.enabled(true,false,true));
        assertFalse(BoundaryVisibility.enabled(true,true,false));
        assertFalse(BoundaryVisibility.showRegion(true,true,true,true));
        assertFalse(BoundaryVisibility.showRegion(false,false,false,false));
        assertTrue(BoundaryVisibility.showRegion(false,true,false,false));
        assertTrue(BoundaryVisibility.showRegion(false,false,true,false));
        assertTrue(BoundaryVisibility.showRegion(false,false,false,true));
    }
    @Test void editRemovalUnloadDimensionAndDisconnectLifecycle() {
        var cache=new LevelScopedBoundaryCache<Object,String,StringBuilder>();
        Object overworld=new Object(), nether=new Object(), reconnected=new Object();
        StringBuilder original=new StringBuilder("small"), replacement=new StringBuilder("large");
        cache.put(overworld,"protector",original);
        original.append(" edited");
        assertEquals("small edited",cache.values(overworld).iterator().next().toString());
        cache.put(overworld,"protector",replacement);
        cache.remove(overworld,"protector",original);
        assertSame(replacement,cache.values(overworld).iterator().next());
        cache.remove(overworld,"protector",replacement);
        assertTrue(cache.values(overworld).isEmpty());
        cache.put(overworld,"protector",original);
        assertTrue(cache.values(nether).isEmpty());
        cache.put(nether,"protector",replacement);
        cache.clear(overworld); // Late old-level unload must not clear the new level.
        assertEquals(1,cache.values(nether).size());
        cache.clear(nether);
        assertTrue(cache.values(nether).isEmpty());
        cache.put(nether,"protector",replacement);
        cache.clear();
        assertTrue(cache.values(reconnected).isEmpty());
    }
    @Test void copiedCitySelectionPerformance() throws Exception {
        var records=JsonParser.parseString(Files.readString(Path.of("porting/region-startup-fixture/PlotLedger.json")))
                .getAsJsonObject().getAsJsonObject("regions");
        var boxes=new ArrayList<AABB>();
        for(var entry:records.entrySet()) {
            var r=entry.getValue().getAsJsonObject();
            if(r.get("global").getAsBoolean()) continue;
            double x=r.get("x").getAsInt()+r.get("offsetX").getAsInt();
            double y=r.get("y").getAsInt()+r.get("offsetY").getAsInt();
            double z=r.get("z").getAsInt()+r.get("offsetZ").getAsInt();
            boxes.add(new AABB(x,y,z,x+r.get("sizeX").getAsInt(),y+r.get("sizeY").getAsInt(),z+r.get("sizeZ").getAsInt()));
        }
        assertEquals(700,records.size()); assertEquals(699,boxes.size());
        Vec3 camera=new Vec3(-350,80,950);
        Frustum[] views=new Frustum[72];
        for(int i=0;i<72;i++) views[i]=frustum((float)Math.toRadians(i*5),camera);
        int selected=0;
        for(int warm=0;warm<2000;warm++) for(var box:boxes)
            if(BoundaryVisibility.withinDistance(box,camera,12) && views[warm%72].isVisible(box)) selected++;
        long start=System.nanoTime();
        for(int frame=0;frame<10000;frame++) for(var box:boxes)
            if(BoundaryVisibility.withinDistance(box,camera,12) && views[frame%72].isVisible(box)) selected++;
        double microseconds=(System.nanoTime()-start)/10000.0/1000;
        assertTrue(selected>0);
        System.out.printf("Copied city: %d bounds, 10000 frames, %.3f us/frame selection (no GPU/world)\n",boxes.size(),microseconds);
    }
}

