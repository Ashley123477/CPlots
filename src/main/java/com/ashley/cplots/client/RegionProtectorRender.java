package com.ashley.cplots.client;

import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.config.CPlotsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** World overlay: independent of protector chunk/section camera culling. */
@EventBusSubscriber(modid = "cplots", value = Dist.CLIENT)
public final class RegionProtectorRender {
    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        var profiles = ClientRegionProfiles.CACHE.values(level);
        if (level == null || !BoundaryVisibility.enabled(CPlotsConfig.CLIENT.showPlotBoundaries.get(),
                mc.getEntityRenderDispatcher().shouldRenderHitBoxes(), mc.player != null)) return;

        Vec3 camera = event.getCamera().getPosition();
        int chunks = BoundaryVisibility.distanceChunks(CPlotsConfig.CLIENT.boundaryDistance.get(),
                mc.options.getEffectiveRenderDistance());
        var pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        boolean drew = false;
        try {
            for (var protector : profiles) {
                if (protector.isRemoved() || protector.getLevel() != level) continue;
                var profile = protector.profile;
                if (profile.getLevel() != level || profile.getOffset() == null || profile.getSize() == null
                        || profile.isGlobal()) continue;
                AABB bounds = profile.getRegion();
                Vec3 color = null;
                if (BoundaryVisibility.showRegion(false, profile.getType() != RegionProfile.Type.NONE,
                        mc.player.isCreative(), mc.player.isSpectator())
                        && BoundaryVisibility.withinDistance(bounds, camera, chunks)
                        && event.getFrustum().isVisible(bounds)) {
                    color = determineColor(profile);
                    LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), bounds,
                            (float) color.x, (float) color.y, (float) color.z, 1.0F);
                    drew = true;
                }
                // Preserve the separate spectator marker; it has its own bounds/distance.
                if (mc.player.isSpectator()) {
                    AABB marker = new AABB(protector.getBlockPos());
                    if (BoundaryVisibility.withinDistance(marker, camera, chunks) && event.getFrustum().isVisible(marker)) {
                        if (color == null) color = determineColor(profile);
                        LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), marker,
                                (float) color.x, (float) color.y, (float) color.z, 1.0F);
                        drew = true;
                    }
                }
            }
            if (drew) buffers.endBatch(RenderType.lines());
        } finally {
            pose.popPose();
        }
    }

    public static Vec3 determineColor(RegionProfile profile) {
        Vec3 color = new Vec3(1, 1, 1);
        if (profile.getRuleSet().ruleSets[5] == RegionRuleSet.RuleOverrideType.ALLOW) color = new Vec3(1, 0, 0);
        else if (profile.getType() == RegionProfile.Type.RESIDENTIAL) color = new Vec3(0, 1, 0);
        else if (profile.getType() == RegionProfile.Type.COMMERCIAL) color = new Vec3(0, 0, 1);
        if (profile.getRentAcceptor() != null && profile.getRentAcceptor().getRemainingRentSeconds() > 0)
            color = color.multiply(0.4F, 0.4F, 0.4F);
        return color;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        ClientRegionProfiles.CACHE.bind(Minecraft.getInstance().level);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) ClientRegionProfiles.CACHE.clear((net.minecraft.world.level.Level) event.getLevel());
    }
    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientRegionProfiles.CACHE.clear();
    }
}
