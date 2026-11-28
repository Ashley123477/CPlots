package com.ashley.cplots.block.entity;

import com.ashley.cplots.api.accessor.CorpseAccessor;
import com.ashley.cplots.api.util.BlockEntityBase;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.helper.NotifyHelper;
import com.ashley.cplots.api.util.helper.RegionHelper;
import com.ashley.cplots.api.util.helper.PlotTemplateSafety;
import com.ashley.cplots.api.util.helper.PlotSnapshotEntities;
import com.ashley.cplots.config.CPlotsConfig;
import com.ashley.cplots.main.CPlots;
import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.registry.BlockEntityRegistry;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.helper.LogHelper;
import de.maxhenkel.corpse.Main;
import de.maxhenkel.corpse.entities.CorpseEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.ResourceLocationException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.phys.AABB;

import java.util.Optional;

public class RegionProtectorBlockEntity extends BlockEntityBase {

    public RegionProfile profile = new RegionProfile(getLevel(), getLocation());

    public long lastSaveTime = 0;
    private boolean registeredWithLedger;
    private String plotFailure = "";
    private boolean plotFailureRequiresChange = true;
    private long nextAutomaticResetCheck;
    private String blockedAutomaticResetRevision;

    public RegionProtectorBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityRegistry.REGION_PROTECTOR.get(), pos, state);
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        profile.bindLevel(level);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        com.ashley.cplots.persistence.PersistentPlots.loadProtector(this);
        registeredWithLedger = com.ashley.cplots.persistence.PersistentPlots.active() && !level.isClientSide;
        if (!level.isClientSide) RegionHelper.allProfiles.put(new RegionHelper.RegionKey(level.dimension(), worldPosition), profile);
        checkForRentAcceptors();
        com.ashley.cplots.client.ClientRegionProfiles.loaded(this);
    }

    @Override
    public void setRemoved() {
        com.ashley.cplots.client.ClientRegionProfiles.removed(this);
        if (profile.getRentAcceptor() != null) profile.getRentAcceptor().regionProtector = null;
        profile.setRentAcceptor(null);
        super.setRemoved();
    }

    @Override public void markUpdated() {
        com.ashley.cplots.persistence.PersistentPlots.captureProtector(this);
        super.markUpdated();
    }

    private ResourceLocation getPlotResourceLocation() {
        ResourceLocation dimension = level.dimension().location();
        return ResourceLocation.fromNamespaceAndPath(CPlotsRef.MOD_ID, "plots/" + dimension.getNamespace() + "/" + dimension.getPath() + "/x" + worldPosition.getX() + "y" + worldPosition.getY() + "z" + worldPosition.getZ());
    }

    public static void tick(Level level, BlockPos pos, BlockState state, RegionProtectorBlockEntity regionProtector) {
        if (!level.isClientSide && !regionProtector.registeredWithLedger) {
            com.ashley.cplots.persistence.PersistentPlots.loadProtector(regionProtector);
            regionProtector.registeredWithLedger = com.ashley.cplots.persistence.PersistentPlots.active();
        }

        if (level.getGameTime() % 20 == 0) {

            if (!level.isClientSide()) {
                RegionHelper.allProfiles.put(new RegionHelper.RegionKey(level.dimension(), pos), regionProtector.profile);
            }

            regionProtector.checkForRentAcceptors();

            //IF PVP
            if (!level.isClientSide && regionProtector.profile.getRuleSet().ruleSets[5] == RegionRuleSet.RuleOverrideType.ALLOW) {

                if (CPlots.isModLoaded("corpse")) for (CorpseEntity entity : level.getEntitiesOfClass(CorpseEntity.class, regionProtector.profile.getRegion())) {

                    if (entity instanceof CorpseAccessor mixin) {

                        if (mixin.getAge() < Main.SERVER_CONFIG.corpseSkeletonTime.get()) {
                            mixin.setAge(Main.SERVER_CONFIG.corpseSkeletonTime.get());
                        }
                    }
                }

            }
        }
    }

    public void checkForRentAcceptors() {

        if (profile.getRentAcceptor() != null) profile.getRentAcceptor().regionProtector = null;

        for (Direction direction : Direction.values()) {

            Location loc = new Location(getLocation(), direction);
            if (!level.hasChunkAt(loc.getBlockPos())) continue;

            if (loc.getBlockEntity() instanceof RentAcceptorBlockEntity rentAcceptor) {
                profile.setRentAcceptor(rentAcceptor);
                rentAcceptor.regionProtector = this;
                com.ashley.cplots.persistence.PersistentPlots.link(this,rentAcceptor);
                return;
            }
        }

        profile.setRentAcceptor(null);
        // A neighbouring chunk may still be loading; only detach on confirmed block absence.
        boolean pending=false;
        for(Direction direction:Direction.values()) {
            BlockPos adjacent=worldPosition.relative(direction);
            if(!level.hasChunkAt(adjacent) || level.getBlockState(adjacent).is(BlockRegistry.RENT_ACCEPTOR.get())) pending=true;
        }
        if(!pending) com.ashley.cplots.persistence.PersistentPlots.link(this,null);
    }
    public AABB getRenderBoundingBox() {
        return profile.getRegion();
    }

    public boolean savePlot() {
        plotFailure = "";
        if (!canAccessPlot()) {
            return false;
        }

        for (int x = 0; x < profile.getRegion().getXsize(); x++) {
            for (int y = 0; y < profile.getRegion().getYsize(); y++) {
                for (int z = 0; z < profile.getRegion().getZsize(); z++) {

                    int xRelative = (int)profile.getRegion().minX + x;
                    int yRelative = (int)profile.getRegion().minY + y;
                    int zRelative = (int)profile.getRegion().minZ + z;

                    BlockState state = level.getBlockState(new BlockPos(xRelative, yRelative, zRelative));

                    if (state.is(BlockRegistry.REGION_PROTECTOR.get()) || state.is(BlockRegistry.RENT_ACCEPTOR.get())) {
                        LogHelper.log(CPlotsRef.MODNAME, "FOUND " + state);
                        return rejectPlot("The snapshot area contains a Region Protector or Rent Acceptor. Exclude control blocks from its bounds.");
                    }
                }
            }
        }

        ResourceLocation structureName = getPlotResourceLocation();
        ServerLevel serverlevel = (ServerLevel) level;
        try {
            // Work on a detached candidate: failed capture/validation/write must retain the old cache and file.
            var candidate = new StructureTemplate();
            candidate.fillFromWorld(level, operationOrigin(), operationSize(), false, Blocks.STRUCTURE_VOID);
            candidate.setAuthor("Admin");
            var tag = candidate.save(new CompoundTag());
            tag.put("entities", PlotSnapshotEntities.capture(serverlevel, profile.getRegion(), operationOrigin()));
            PlotTemplateSafety.validateSnapshot(tag, serverlevel);
            PlotSnapshotEntities.prepare(tag, serverlevel, operationOrigin(), profile.getRegion());
            PlotTemplateSafety.writeSnapshot(serverlevel, structureName, tag);
            serverlevel.getStructureManager().remove(structureName);
            lastSaveTime = System.currentTimeMillis();
            clearAutomaticResetRetry();
            markUpdated();
            return true;
        } catch (IllegalArgumentException invalid) {
            return rejectPlot("The snapshot cannot be saved: " + invalid.getMessage());
        } catch (java.io.IOException error) {
            CPlots.LOGGER.error("Plot snapshot write failed at {}: {}", worldPosition, error.getMessage());
            return rejectPlot("The snapshot could not be written. The previous snapshot was retained. Check world-folder permissions and atomic file replacement support.");
        }
    }

    public boolean loadPlot(ServerLevel serverLevel) {
        clearAutomaticResetRetry();
        plotFailure = "";
        plotFailureRequiresChange = true;
        if (serverLevel != level) return rejectPlot("The protector belongs to another dimension.");
        if (!canAccessPlot()) return false;
        ResourceLocation structureName = getPlotResourceLocation();
        StructureTemplateManager structuremanager = serverLevel.getStructureManager();

        Optional<StructureTemplate> optional;
        try {
            if (!com.ashley.cplots.api.util.helper.PlotTemplateSafety.canRead(serverLevel, structureName)) return rejectPlot("The snapshot could not be validated. Check its block/item registrations and the server log.");
            // External snapshot repairs must replace vanilla's cached copy too.
            if (PlotTemplateSafety.hasSource(serverLevel, structureName)) structuremanager.remove(structureName);
            optional = structuremanager.get(structureName);
            if (optional.isEmpty() && level.dimension().equals(Level.OVERWORLD)) {
                // Legacy snapshots had no dimension in their filename.
                ResourceLocation legacy = ResourceLocation.fromNamespaceAndPath(CPlotsRef.MOD_ID,
                        "plots/x" + worldPosition.getX() + "y" + worldPosition.getY() + "z" + worldPosition.getZ());
                if (!com.ashley.cplots.api.util.helper.PlotTemplateSafety.canRead(serverLevel, legacy)) return rejectPlot("The legacy snapshot could not be validated. Check its block/item registrations and the server log.");
                if (PlotTemplateSafety.hasSource(serverLevel, legacy)) structuremanager.remove(legacy);
                optional = structuremanager.get(legacy);
            }
        }

        catch (ResourceLocationException resourcelocationexception) {
            return rejectPlot("The plot snapshot path is invalid.");
        }

        return optional.isPresent() ? loadPlot(serverLevel, optional.get()) : rejectPlot("No saved snapshot exists for this plot. Save one before loading.");
    }

    /** Operator requests report through vanilla chat, which also works outside the rent screen. */
    public boolean savePlot(Player operator) {
        boolean saved = savePlot();
        reportPlotResult(operator, saved, "Plot snapshot saved.");
        return saved;
    }

    public boolean loadPlot(ServerLevel serverLevel, Player operator) {
        boolean loaded = loadPlot(serverLevel);
        reportPlotResult(operator, loaded, "Plot snapshot loaded.");
        return loaded;
    }

    /** Explicit recovery never removes entities or ends a tenancy. Pending backups block new resets. */
    public boolean recoverPlot(ServerLevel serverLevel) {
        plotFailure="";
        if (serverLevel!=level || !canAccessPlot()) return false;
        try {
            var backup=com.ashley.cplots.api.util.helper.PlotResetRecovery.open(serverLevel,worldPosition,operationOrigin(),operationSize());
            backup.restore(); backup.complete(); clearAutomaticResetRetry(); return true;
        } catch (java.io.IOException | RuntimeException error) {
            return rejectPlot("Recovery failed; backup retained: "+error.getMessage());
        }
    }
    public String getPlotFailure() { return plotFailure; }

    private boolean rejectPlot(String reason) { plotFailure = reason; return false; }

    private void clearAutomaticResetRetry() {
        blockedAutomaticResetRevision = null;
        nextAutomaticResetCheck = 0;
    }

    /** Permanent failures are retried only after an input changes; unavailable chunks retry after five seconds. */
    public boolean loadPlotAutomatically(ServerLevel serverLevel) {
        long tick = serverLevel.getGameTime();
        if (tick < nextAutomaticResetCheck) return false;
        String revision = automaticResetRevision(serverLevel);
        if (revision.equals(blockedAutomaticResetRevision)) {
            nextAutomaticResetCheck = tick + 100;
            return false;
        }
        boolean loaded = loadPlot(serverLevel);
        if (!loaded) {
            nextAutomaticResetCheck = tick + 100;
            if (plotFailureRequiresChange) {
                blockedAutomaticResetRevision = revision;
                CPlots.LOGGER.warn("Automatic plot reset at {} in {} suspended until its snapshot or settings change: {}",
                        worldPosition, serverLevel.dimension().location(), plotFailure);
            }
        }
        return loaded;
    }

    private String automaticResetRevision(ServerLevel serverLevel) {
        ResourceLocation id = getPlotResourceLocation();
        ResourceLocation legacy = ResourceLocation.fromNamespaceAndPath(CPlotsRef.MOD_ID,
                "plots/x" + worldPosition.getX() + "y" + worldPosition.getY() + "z" + worldPosition.getZ());
        return profile.getType() + ":" + profile.getOffset().getBlockPos() + ":" + profile.getSize().getBlockPos()
                + ":" + CPlotsConfig.COMMON.maximumPlotSaveVolume.get() + ":" + lastSaveTime
                + ":" + PlotTemplateSafety.resourceRevision + ":" + snapshotStamp(serverLevel, id)
                + ":" + (serverLevel.dimension().equals(Level.OVERWORLD) ? snapshotStamp(serverLevel, legacy) : "");
    }

    private static String snapshotStamp(ServerLevel level, ResourceLocation id) {
        try {
            var attributes = java.nio.file.Files.readAttributes(PlotTemplateSafety.file(level, id), java.nio.file.attribute.BasicFileAttributes.class);
            return attributes.lastModifiedTime() + ":" + attributes.size() + ":" + attributes.fileKey();
        } catch (java.nio.file.NoSuchFileException absent) { return "missing"; }
        catch (java.io.IOException error) { return error.getClass().getName(); }
    }

    private void reportPlotResult(Player operator, boolean success, String message) {
        operator.sendSystemMessage(net.minecraft.network.chat.Component.literal(success ? message : "Plot operation failed: " + plotFailure)
                .withStyle(success ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    private boolean canAccessPlot() {
        if (level == null || level.isClientSide) return rejectPlot("Plot operations require a server world.");
        if (profile.getType() == RegionProfile.Type.NONE) return rejectPlot("Set the region type to Residential or Commercial first.");
        if (com.ashley.cplots.persistence.ExistingRegionGeometry.error(worldPosition, profile.getOffset().getBlockPos(), profile.getSize().getBlockPos()) != null)
            return rejectPlot("The plot geometry is invalid. Correct its offset and size first.");
        var size = operationSize();
        if (size.getX() <= 0 || size.getY() <= 0 || size.getZ() <= 0
                || size.getX() > CPlotsConfig.COMMON.maximumPlotSaveVolume.get() / (long) size.getY() / size.getZ())
            return rejectPlot("The plot is empty or exceeds the configured maximum snapshot volume.");
        BlockPos origin = operationOrigin();
        if (origin.getX() < -30_000_000 || (long)origin.getX()+size.getX()>30_000_000
                || origin.getZ() < -30_000_000 || (long)origin.getZ()+size.getZ()>30_000_000) return rejectPlot("The plot exceeds the world's horizontal bounds.");
        if (origin.getY() < level.getMinBuildHeight() || (long) origin.getY() + size.getY() > level.getMaxBuildHeight()) return rejectPlot("The plot exceeds this dimension's build heights.");
        for (int x = origin.getX() >> 4; x <= (origin.getX() + size.getX() - 1) >> 4; x++) {
            for (int z = origin.getZ() >> 4; z <= (origin.getZ() + size.getZ() - 1) >> 4; z++) {
                if (!level.hasChunk(x, z)) {
                    plotFailureRequiresChange = false;
                    return rejectPlot("Load every chunk inside the plot before saving or loading a snapshot.");
                }
                if (!com.ashley.cplots.api.util.helper.PlotEntityReadiness.ready((ServerLevel) level, x, z)) {
                    plotFailureRequiresChange = false;
                    return rejectPlot("Wait until every plot chunk's entities finish loading and are tracked before saving or loading a snapshot.");
                }
            }
        }
        return true;
    }

    private BlockPos operationOrigin() {
        AABB box = profile.getRegion();
        return new BlockPos((int)box.minX, (int)box.minY, (int)box.minZ);
    }

    private BlockPos operationSize() {
        AABB box = profile.getRegion();
        return new BlockPos((int)box.getXsize(), (int)box.getYsize(), (int)box.getZsize());
    }

    private boolean loadPlot(ServerLevel serverLevel, StructureTemplate structureTemplate) {

        Vec3i regionSizeVec = operationSize();
        Vec3i templateSize = structureTemplate.getSize();

        if (!regionSizeVec.equals(templateSize)) {
            return rejectPlot("The saved snapshot size differs from the current plot bounds. Restore the original bounds or save a new snapshot.");
        }

        java.util.List<net.minecraft.world.entity.Entity> replacements;
        try {
            // Also inspect the effective template: a cached/programmatically created one may have no file.
            var tag = structureTemplate.save(new CompoundTag());
            PlotTemplateSafety.validateSnapshot(tag, serverLevel);
            replacements = PlotSnapshotEntities.prepare(tag, serverLevel, operationOrigin(), profile.getRegion());
        } catch (IllegalArgumentException invalid) {
            return rejectPlot("The snapshot cannot be placed: " + invalid.getMessage());
        }

        StructurePlaceSettings structureplacesettings = new StructurePlaceSettings();
        structureplacesettings.setIgnoreEntities(true); // The prepared forest restores passengers and checks spawn results.
        structureplacesettings.addProcessor(new com.ashley.cplots.compat.PreserveEconomyProcessor());

        BlockPos blockpos1 = operationOrigin();
        var previousEntities = serverLevel.getEntities((net.minecraft.world.entity.Entity) null, profile.getRegion(),
                entity -> !(entity instanceof Player) && profile.getRegion().contains(entity.position()));

        com.ashley.cplots.api.util.helper.PlotResetRecovery backup;
        try {
            backup=com.ashley.cplots.api.util.helper.PlotResetRecovery.capture(serverLevel,worldPosition,operationOrigin(),operationSize());
        } catch (java.io.IOException | RuntimeException error) {
            return rejectPlot("Cannot create reset backup; plot unchanged: "+error.getMessage());
        }

        try {
            for (BlockPos pos : BlockPos.betweenClosed((int) profile.getRegion().minX, (int) profile.getRegion().minY, (int) profile.getRegion().minZ, (int) profile.getRegion().maxX - 1, (int) profile.getRegion().maxY - 1, (int) profile.getRegion().maxZ - 1)) {
                BlockEntity blockentity = serverLevel.getBlockEntity(pos);
                if (com.ashley.cplots.compat.PreserveEconomyProcessor.preserved(serverLevel.getBlockState(pos))) continue;
                Clearable.tryClear(blockentity);
                if (serverLevel.isWaterAt(pos)) {
                    serverLevel.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                }
            }

            boolean placed = structureTemplate.placeInWorld(serverLevel, blockpos1, blockpos1, structureplacesettings, serverLevel.getRandom(), 2);
            if (!placed || !PlotSnapshotEntities.spawn(serverLevel,replacements)) {
                plotFailureRequiresChange=false;
                return rollbackReset(backup,"Snapshot placement or entity spawning was rejected");
            }
        } catch (RuntimeException error) {
            PlotSnapshotEntities.discardReplacements(serverLevel,replacements.stream().flatMap(net.minecraft.world.entity.Entity::getSelfAndPassengers).toList());
            CPlots.LOGGER.error("Plot reset failed at {}; restoring its block backup",worldPosition,error);
            plotFailureRequiresChange=false;
            return rollbackReset(backup,"A reset callback failed");
        }
        // Commit entities and tenancy only after blocks and every entity have been accepted.
        PlotSnapshotEntities.discard(serverLevel, previousEntities);
        com.ashley.cplots.persistence.PersistentPlots.completeReset(profile);
        try { backup.complete(); }
        catch (java.io.IOException error) { CPlots.LOGGER.error("Reset succeeded but recovery backup cleanup failed at {}",worldPosition,error); }
        return true;
    }

    private boolean rollbackReset(com.ashley.cplots.api.util.helper.PlotResetRecovery backup,String reason) {
        try {
            backup.restore(); backup.complete();
            return rejectPlot(reason+". Original blocks, inventories, entities and tenancy were retained.");
        } catch (java.io.IOException | RuntimeException error) {
            plotFailureRequiresChange=true;
            var file=com.ashley.cplots.api.util.helper.PlotResetRecovery.file((ServerLevel)level,worldPosition);
            CPlots.LOGGER.error("Plot rollback failed at {}; backup retained at {}",worldPosition,file,error);
            return rejectPlot(reason+". Rollback could not finish; backup retained at "+file+". Use /cplots plots recover <dimension> <protector> after fixing the cause.");
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);

        profile.loadFromNBT(tag);

        lastSaveTime = tag.getLong("LastSaveTime");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);

        profile.saveToNBT(tag);

        tag.putLong("LastSaveTime", lastSaveTime);
    }
}
