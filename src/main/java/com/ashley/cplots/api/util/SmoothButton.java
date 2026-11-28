package com.ashley.cplots.api.util;


import com.ashley.cplots.api.screen.ScreenRect;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class SmoothButton extends Button {

    public final ScreenRect rect;

    public SmoothButton(int x, int y, int width, Component text, OnPress onPress) {
        super(x, y, width, 16, text, onPress, Button.DEFAULT_NARRATION);
        this.rect = new ScreenRect(x, y, width, 16);
    }

    public void setPosition(int x, int y) {
        this.rect.x = x;
        this.rect.y = y;
        this.setX(x);
        this.setY(y);
    }

    @Override
    public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        if (this.visible) {
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, ResourceLocation.fromNamespaceAndPath("cplots", "textures/gui/gui_textures.png"));
            RenderSystem.defaultBlendFunc();

            // Define dimensions for each part of the button
            int leftCapWidth = 4; // Width of the left cap in pixels
            int rightCapWidth = 4; // Width of the right cap in pixels
            int centerWidth = this.rect.width - leftCapWidth - rightCapWidth; // Width of the center

            // Ensure centerWidth is non-negative
            if (centerWidth < 0) {
                throw new IllegalArgumentException("Button width too small for caps.");
            }

            // Adjust shader color based on hover and active states
            if (this.rect.contains(mouseX, mouseY)) {
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, this.alpha); // Full brightness on hover
                this.isHovered = true;
            } else {
                RenderSystem.setShaderColor(0.8F, 0.8F, 0.8F, this.alpha); // Dimmed when not hovered
                this.isHovered = false;
            }

            if (!this.active) {
                RenderSystem.setShaderColor(0.5F, 0.5F, 0.5F, this.alpha); // Dimmed for inactive buttons
            }

            // Render the left cap
            guiGraphics.blit(
                    ResourceLocation.fromNamespaceAndPath("cplots", "textures/gui/gui_textures.png"),
                    this.rect.x,                // Screen X position
                    this.rect.y,                // Screen Y position
                    0,                          // Texture U position
                    0,                          // Texture V position
                    leftCapWidth,               // Width of the left cap
                    this.rect.height            // Height of the button
            );

            // Render the center part (stretched)
            guiGraphics.blit(
                    ResourceLocation.fromNamespaceAndPath("cplots", "textures/gui/gui_textures.png"),
                    this.rect.x + leftCapWidth, // Screen X position (after the left cap)
                    this.rect.y,                // Screen Y position
                    leftCapWidth,               // Texture U position (start of the center)
                    0,                          // Texture V position
                    centerWidth,                // Width of the center
                    this.rect.height            // Height of the button
            );

            // Render the right cap
            guiGraphics.blit(
                    ResourceLocation.fromNamespaceAndPath("cplots", "textures/gui/gui_textures.png"),
                    this.rect.x + leftCapWidth + centerWidth, // Screen X position (after the center)
                    this.rect.y,                              // Screen Y position
                    256 - rightCapWidth,                     // Texture U position (start of the right cap)
                    0,                                       // Texture V position
                    rightCapWidth,                           // Width of the right cap
                    this.rect.height                         // Height of the button
            );

            // Reset shader color to default
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

            // Draw the button text
            Component message = this.getMessage();
            var font = Minecraft.getInstance().font;
            int textColor = this.active ? 0xFFFFFF : 0xA0A0A0;
            int textX = this.rect.x + (this.rect.width - font.width(message)) / 2;
            int textY = this.rect.y + (this.rect.height - 8) / 2;
            guiGraphics.drawString(font, message, textX, textY, textColor, false);
        }
    }


}
