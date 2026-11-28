package com.ashley.cplots.screen;

import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.screen.menu.MineGeneratorMenu;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class MineGeneratorScreen extends AbstractContainerScreen<MineGeneratorMenu> {

    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(CPlotsRef.MOD_ID, "textures/gui/mine_generator.png");

    public MineGeneratorScreen(MineGeneratorMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth = 176; // Standard width for container GUIs
        this.imageHeight = 155;
    }

    @Override
    protected void init() {
        super.init();
        // Center the GUI on the screen
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        // Bind the texture and render the GUI background
        RenderSystem.setShaderTexture(0, TEXTURE);
        guiGraphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        // Render the title ("Mine Generator") at the top
        guiGraphics.drawString(this.font, this.title,8, 6, 0x404040, false);
        // Skip rendering the default inventory label
    }


    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Render the background and the container
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        // Render tooltips, if any
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }
}
