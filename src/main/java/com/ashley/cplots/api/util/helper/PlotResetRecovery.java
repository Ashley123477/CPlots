package com.ashley.cplots.api.util.helper;

import com.ashley.cplots.compat.PreserveEconomyProcessor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraft.world.level.storage.LevelResource;
import java.io.IOException;
import java.nio.file.*;
import java.util.Arrays;

/** A block/inventory preimage committed before reset mutation. Entities and tenancy commit separately. */
public final class PlotResetRecovery {
    private final ServerLevel level;
    private final BlockPos origin;
    private final StructureTemplate template;
    private final CompoundTag data;
    private final Path file;
    private PlotResetRecovery(ServerLevel level, BlockPos origin, StructureTemplate template, CompoundTag data, Path file) {
        this.level=level; this.origin=origin; this.template=template; this.data=data; this.file=file;
    }
    public static Path file(ServerLevel level, BlockPos protector) {
        var dimension=level.dimension().location();
        return level.getServer().getWorldPath(LevelResource.ROOT).resolve("data/cplots/reset-recovery")
                .resolve(dimension.getNamespace()).resolve(dimension.getPath())
                .resolve("x"+protector.getX()+"y"+protector.getY()+"z"+protector.getZ()+".nbt");
    }
    public static PlotResetRecovery capture(ServerLevel level, BlockPos protector, BlockPos origin, BlockPos size) throws IOException {
        Path target=file(level,protector);
        if (Files.exists(target)) throw new IOException("An earlier reset recovery is pending: "+target);
        var template=new StructureTemplate();
        template.fillFromWorld(level,origin,size,false,null);
        var tag=template.save(new CompoundTag());
        tag.putIntArray("CPlotsRecoveryOrigin",new int[]{origin.getX(),origin.getY(),origin.getZ()});
        // Validation must happen before cleanup, including unresolved native inventory data.
        PlotTemplateSafety.validateSnapshot(tag,level);
        Files.createDirectories(target.getParent());
        Path temporary=Files.createTempFile(target.getParent(),"reset-", ".tmp");
        try {
            NbtIo.writeCompressed(tag,temporary);
            Files.move(temporary,target,StandardCopyOption.ATOMIC_MOVE);
        } finally { Files.deleteIfExists(temporary); }
        return new PlotResetRecovery(level,origin.immutable(),template,tag,target);
    }
    public static PlotResetRecovery open(ServerLevel level, BlockPos protector, BlockPos origin, BlockPos size) throws IOException {
        Path path=file(level,protector);
        var tag=NbtIo.readCompressed(path,NbtAccounter.unlimitedHeap());
        if (!Arrays.equals(tag.getIntArray("CPlotsRecoveryOrigin"),new int[]{origin.getX(),origin.getY(),origin.getZ()}))
            throw new IOException("Restore the plot's original offset before recovery");
        var dimensions=tag.getList("size",Tag.TAG_INT);
        if (dimensions.size()!=3 || dimensions.getInt(0)!=size.getX() || dimensions.getInt(1)!=size.getY() || dimensions.getInt(2)!=size.getZ())
            throw new IOException("Restore the plot's original size before recovery");
        PlotTemplateSafety.validateSnapshot(tag,level);
        var template=new StructureTemplate(); template.load(level.holderLookup(net.minecraft.core.registries.Registries.BLOCK),tag);
        return new PlotResetRecovery(level,origin.immutable(),template,tag,path);
    }
    public void restore() throws IOException {
        var settings=new StructurePlaceSettings().setIgnoreEntities(true).setKnownShape(true);
        settings.addProcessor(new PreserveEconomyProcessor());
        if (!template.placeInWorld(level,origin,origin,settings,level.random,2)) throw new IOException("Recovery block placement failed");
        // Vanilla structure placement randomizes loot-table seeds. Restore the complete original NBT afterwards.
        for (var raw:data.getList("blocks",Tag.TAG_COMPOUND)) {
            var record=(CompoundTag)raw;
            if (!record.contains("nbt",Tag.TAG_COMPOUND)) continue;
            var relative=record.getList("pos",Tag.TAG_INT);
            var pos=origin.offset(relative.getInt(0),relative.getInt(1),relative.getInt(2));
            if (PreserveEconomyProcessor.preserved(level.getBlockState(pos))) continue;
            BlockEntity block=level.getBlockEntity(pos);
            if (block==null) throw new IOException("Recovery block entity missing at "+pos);
            block.loadWithComponents(record.getCompound("nbt").copy(),level.registryAccess());
            block.setChanged(); level.sendBlockUpdated(pos,block.getBlockState(),block.getBlockState(),3);
        }
    }
    public void complete() throws IOException { Files.deleteIfExists(file); }
}
