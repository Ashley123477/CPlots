package com.ashley.cplots.api.util;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public abstract class ScreenContainerBase<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    public ResourceLocation textureLocation;

    public ScreenContainerBase(T menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
    }

    public int getScreenX() {
        return (this.width - this.imageWidth) / 2;
    }

    public int getScreenY() {
        return (this.height - this.imageHeight) / 2;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        if (this.textureLocation != null) {
            guiGraphics.pose().pushPose();
            guiGraphics.blit(textureLocation, getScreenX(), getScreenY(), 0, 0, this.imageWidth, this.imageHeight);
            guiGraphics.pose().popPose();
        }
    }
}
