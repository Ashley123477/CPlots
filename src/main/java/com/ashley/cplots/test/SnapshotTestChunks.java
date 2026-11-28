package com.ashley.cplots.test;

import com.ashley.cplots.mixin.ServerLevelAccessor;
import com.ashley.cplots.api.util.helper.PlotEntityReadiness;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.Visibility;
import java.util.*;

/** Far-away fixtures must load entity data as well as block data before snapshot operations. */
final class SnapshotTestChunks {
    interface Scenario { void run() throws Exception; }
    static void prepare(GameTestHelper h,BlockPos start,BlockPos size,Scenario scenario) {
        prepare(h,h.getLevel(),start,size,scenario);
    }
    static void prepare(GameTestHelper h,net.minecraft.server.level.ServerLevel level,BlockPos start,BlockPos size,Scenario scenario) {
        var manager=((ServerLevelAccessor)level).cplots$entityManager();
        var chunks=new ArrayList<ChunkPos>();
        for(int x=start.getX()>>4;x<=(start.getX()+size.getX()-1)>>4;x++)
            for(int z=start.getZ()>>4;z<=(start.getZ()+size.getZ()-1)>>4;z++) {
                level.getChunk(x,z); var chunk=new ChunkPos(x,z); chunks.add(chunk);
                level.setChunkForced(x,z,true); manager.updateChunkStatus(chunk,Visibility.TICKING);
            }
        h.runAfterDelay(20,()->{
            try {
                for(var chunk:chunks) {
                    manager.updateChunkStatus(chunk,Visibility.TICKING);
                    h.assertTrue(PlotEntityReadiness.ready(level,chunk.x,chunk.z),"Fixture entities did not finish loading");
                }
                scenario.run();
            } catch(Exception error) { h.fail(error.toString()); }
            finally { for(var chunk:chunks) level.setChunkForced(chunk.x,chunk.z,false); }
        });
    }
}
