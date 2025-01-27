package com.ashley.cplots.client;

import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import com.calemi.ccore.api.general.Location;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class RegionProtectorRender implements BlockEntityRenderer<RegionProtectorBlockEntity> {

    public RegionProtectorRender(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(RegionProtectorBlockEntity regionProtector, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (mc.getEntityRenderDispatcher().shouldRenderHitBoxes() && regionProtector != null) {
            RegionProfile profile = regionProtector.profile;

            // Check for valid profile offsets and sizes
            if (profile.getOffset() != null && profile.getSize() != null) {
                if (profile.isGlobal()) return;

                Vec3 color = determineColor(profile);

                VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.lines());

                // Convert Location to BlockPos
                BlockPos offset = toBlockPos(profile.getOffset());
                BlockPos size = toBlockPos(profile.getSize());

                if (profile.getType() != RegionProfile.Type.NONE || player.isCreative() || player.isSpectator()) {
                    renderBox(poseStack, vertexConsumer, offset, size, color);
                }

                if (player.isSpectator()) {
                    renderSpectatorBox(poseStack, vertexConsumer, color);
                }
            }
        }
    }

    private BlockPos toBlockPos(Location location) {
        return new BlockPos(location.getX(), location.getY(), location.getZ());
    }


    private Vec3 determineColor(RegionProfile profile) {
        // Determine the color based on profile type and rules
        Vec3 color = new Vec3(1, 1, 1);

        if (profile.getRuleSet().ruleSets[5] == RegionRuleSet.RuleOverrideType.ALLOW) {
            color = new Vec3(1, 0, 0);
        } else if (profile.getType() == RegionProfile.Type.RESIDENTIAL) {
            color = new Vec3(0, 1, 0);
        } else if (profile.getType() == RegionProfile.Type.COMMERCIAL) {
            color = new Vec3(0, 0, 1);
        }

        if (profile.getRentAcceptor() != null && profile.getRentAcceptor().getRemainingRentSeconds() > 0) {
            color = color.multiply(0.4F, 0.4F, 0.4F);
        }

        return color;
    }

    private void renderBox(PoseStack poseStack, VertexConsumer vertexConsumer, BlockPos offset, BlockPos size, Vec3 color) {
        // Render the main box
        LevelRenderer.renderLineBox(poseStack, vertexConsumer,
                offset.getX(), offset.getY(), offset.getZ(),
                offset.getX() + size.getX(), offset.getY() + size.getY(), offset.getZ() + size.getZ(),
                (float) color.x, (float) color.y, (float) color.z, 1.0F);
    }

    private void renderSpectatorBox(PoseStack poseStack, VertexConsumer vertexConsumer, Vec3 color) {
        // Render a simple box for spectators
        LevelRenderer.renderLineBox(poseStack, vertexConsumer,
                0, 0, 0, 1, 1, 1,
                (float) color.x, (float) color.y, (float) color.z, 1.0F);
    }

    @Override
    public boolean shouldRender(RegionProtectorBlockEntity regionProtector, Vec3 cameraPos) {
        return true;
    }

    @Override
    public boolean shouldRenderOffScreen(RegionProtectorBlockEntity regionProtector) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 64; // Default render distance in blocks
    }
}
