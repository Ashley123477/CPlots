package com.ashley.cplots.api.util;

import com.calemi.ccore.api.general.helper.ScreenHelper;
import com.calemi.ccore.api.screen.ScreenRect;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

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
            // Bind the texture for the button
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, new ResourceLocation("cplots", "textures/gui/gui_textures.png"));

            // Save the default shader color
            RenderSystem.defaultBlendFunc();

            // Determine hover and active states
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

            // Draw the button background
            guiGraphics.blit(new ResourceLocation("cplots", "textures/gui/gui_textures.png"),
                    this.rect.x, this.rect.y, 0, 0, this.rect.width, this.rect.height);

            // Reset shader color to default to prevent affecting other elements
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

            // Get the font renderer from Minecraft
            var font = Minecraft.getInstance().font;

            // Draw the button text without shadow
            Component message = this.getMessage();
            int textColor = this.active ? 0xFFFFFF : 0xA0A0A0;
            int textX = this.rect.x + (this.rect.width - font.width(message)) / 2; // Center horizontally
            int textY = this.rect.y + (this.rect.height - 8) / 2; // Center vertically
            guiGraphics.drawString(font, message, textX, textY, textColor, false); // false disables shadow
        }
    }

}
