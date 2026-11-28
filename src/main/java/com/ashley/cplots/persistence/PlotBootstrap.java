package com.ashley.cplots.persistence;

import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.registry.BlockRegistry;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import java.io.*;
import java.nio.file.*;

/** One-time READ-ONLY census of native CPlots block entities. No chunks are loaded, converted, reset or saved. */
final class PlotBootstrap {
    static void index(MinecraftServer server, PlotLedger ledger) {
        try {
            for(var level:server.getAllLevels()) {
                Path directory=DimensionType.getStorageFolder(level.dimension(),server.getWorldPath(LevelResource.ROOT)).resolve("region");
                if(!Files.isDirectory(directory)) continue;
                try(var files=Files.list(directory)) {
                    for(Path file:files.filter(p -> p.getFileName().toString().matches("r\\.-?\\d+\\.-?\\d+\\.mca")).toList()) {
                        String[] parts=file.getFileName().toString().split("\\.");
                        int rx=Integer.parseInt(parts[1]), rz=Integer.parseInt(parts[2]);
                        try(var region=new RandomAccessFile(file.toFile(),"r")) {
                            if(region.length()<8192) {
                                // Minecraft can leave newly allocated, unused region files empty.
                                boolean empty=true;
                                while(region.getFilePointer()<region.length()) if(region.readByte()!=0) { empty=false; break; }
                                if(empty) continue;
                                throw new IOException("Truncated nonempty region header: "+file);
                            }
                            for(int index=0;index<1024;index++) {
                                region.seek(index*4L); int location=region.readInt();
                                if(location==0) continue;
                                long sector=(location>>>8)*4096L;
                                if(sector<8192 || sector+5>region.length()) throw new IOException("Invalid region sector: "+file);
                                region.seek(sector); int length=region.readInt(), codec=region.readUnsignedByte();
                                if(length<1 || length>64*1024*1024 || sector+4L+length>region.length()) throw new IOException("Invalid chunk size: "+file);
                                var version=RegionFileVersion.fromId(codec&127);
                                if(version==null || (codec&127)==127) throw new IOException("Unsupported chunk codec: "+file);
                                InputStream raw;
                                if((codec&128)!=0) raw=Files.newInputStream(directory.resolve("c."+(rx*32+(index&31))+"."+(rz*32+(index>>5))+".mcc"));
                                else { byte[] compressed=new byte[length-1]; region.readFully(compressed); raw=new ByteArrayInputStream(compressed); }
                                CompoundTag chunk;
                                try(var data=new DataInputStream(version.wrap(raw))) { chunk=NbtIo.read(data,NbtAccounter.create(64*1024*1024)); }
                                for(Tag value:chunk.getList("block_entities",Tag.TAG_COMPOUND)) {
                                    CompoundTag tag=(CompoundTag)value;
                                    BlockPos pos=new BlockPos(tag.getInt("x"),tag.getInt("y"),tag.getInt("z"));
                                    String key=PersistentPlots.key(level,pos);
                                    if(tag.getString("id").equals("cplots:region_protector") && !ledger.regions.containsKey(key)) {
                                        var block=new RegionProtectorBlockEntity(pos,BlockRegistry.REGION_PROTECTOR.get().defaultBlockState());
                                        block.setLevel(level); block.loadWithComponents(tag,level.registryAccess());
                                        var p=block.profile; var r=new PlotLedger.Region();
                                        r.dimension=level.dimension().location().toString(); r.x=pos.getX(); r.y=pos.getY(); r.z=pos.getZ();
                                        r.offsetX=p.getOffset().getX(); r.offsetY=p.getOffset().getY(); r.offsetZ=p.getOffset().getZ();
                                        r.sizeX=p.getSize().getX(); r.sizeY=p.getSize().getY(); r.sizeZ=p.getSize().getZ();
                                        r.priority=p.getPriority(); r.type=p.getType().getIndex(); r.global=p.isGlobal();
                                        for(int i=0;i<6;i++) r.rules[i]=p.getRuleSet().ruleSets[i].getIndex();
                                        PersistentPlots.validateRegion(key,r);
                                        ledger.regions.put(key,r);
                                    } else if(tag.getString("id").equals("cplots:rent_acceptor") && !ledger.leases.containsKey(key)) {
                                        var block=new RentAcceptorBlockEntity(pos,BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
                                        block.setLevel(level); block.loadWithComponents(tag,level.registryAccess());
                                        var l=new PlotLedger.Lease(); l.dimension=level.dimension().location().toString(); l.x=pos.getX(); l.y=pos.getY(); l.z=pos.getZ();
                                        l.tenant=block.residentTeamID; l.tenantName=block.residentTeamName; l.type=block.rentType; l.fileKey=block.fileKey;
                                        l.hours=block.maxRentHours; l.cost=block.costToFillRentTime; l.expires=block.rentExpirySeconds;
                                        l.resetSince=block.lastRentDepleteTimeSeconds; l.resetDelay=block.plotResetTimeSeconds; l.autoReset=block.autoPlotReset; l.reset=block.isPlotReset;
                                        for(int i=0;i<6;i++) l.overrides[i]=block.regionRuleSetOverride.ruleSets[i].getIndex();
                                        ledger.leases.put(key,l);
                                    }
                                }
                            }
                        }
                    }
                }
            }
            for(var r:ledger.regions.values()) if(r.leaseKey==null) for(Direction direction:Direction.values()) {
                String adjacent=PlotLedger.key(r.dimension,r.x+direction.getStepX(),r.y+direction.getStepY(),r.z+direction.getStepZ());
                if(ledger.leases.containsKey(adjacent)) { r.leaseKey=adjacent; break; }
            }
            ledger.indexed=true;
        } catch(IOException | RuntimeException error) {
            throw new IllegalStateException("Native CPlots census failed; world chunk files preserved and protection startup aborted",error);
        }
    }
}
