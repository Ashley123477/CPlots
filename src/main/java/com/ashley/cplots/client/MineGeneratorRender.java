package com.ashley.cplots.client;

import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class MineGeneratorRender implements BlockEntityRenderer<MineGeneratorBlockEntity> {

    public MineGeneratorRender(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(MineGeneratorBlockEntity mineGenerator, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        Minecraft mc = Minecraft.getInstance();

        if (mc.player != null && (mc.player.isCreative() || mc.player.isSpectator()) && mc.getEntityRenderDispatcher().shouldRenderHitBoxes()) {
            if (mineGenerator != null && mineGenerator.getRegionOffset() != null && mineGenerator.getRegionSize() != null) {
                // Compute the region box coordinates relative to the block's origin
                double minX = mineGenerator.getRegionOffset().getX();
                double minY = mineGenerator.getRegionOffset().getY();
                double minZ = mineGenerator.getRegionOffset().getZ();

                double maxX = minX + mineGenerator.getRegionSize().getX();
                double maxY = minY + mineGenerator.getRegionSize().getY();
                double maxZ = minZ + mineGenerator.getRegionSize().getZ();

                // Render the box
                VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.lines());
                LevelRenderer.renderLineBox(poseStack, vertexConsumer,
                        minX, minY, minZ,
                        maxX, maxY, maxZ,
                        1.0F, 1.0F, 0.0F, 1.0F);
            }
        }
    }

    @Override
    public boolean shouldRender(MineGeneratorBlockEntity mineGenerator, Vec3 cameraPos) {
        if (mineGenerator == null || mineGenerator.getBlockPos() == null) return false;

        // Calculate the squared distance between the block position and the camera position
        double distanceSq = mineGenerator.getBlockPos().distToCenterSqr(cameraPos);
        return distanceSq <= getViewDistance() * getViewDistance();
    }

    @Override
    public boolean shouldRenderOffScreen(MineGeneratorBlockEntity mineGenerator) {
        return true; // Allow rendering even if not in direct view
    }

    @Override
    public int getViewDistance() {
        return 128; // Set a reasonable view distance
    }
}
