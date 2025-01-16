package com.ashley.cplots.api.util;

import com.calemi.ccore.api.general.helper.ScreenHelper;
import com.calemi.ccore.api.screen.ScreenRect;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

public abstract class ScreenBase extends Screen {

    protected ResourceLocation textureLocation;
    protected final Player player;
    protected final InteractionHand hand;

    protected ScreenBase(Player player, InteractionHand hand) {
        super(Component.literal("Help"));
        this.player = player;
        this.hand = hand;
    }

    /**
     * Draws the GUI background layer.
     */
    protected abstract void drawGuiBackground(GuiGraphics guiGraphics, int mouseX, int mouseY);

    /**
     * Draws the GUI foreground layer.
     */
    protected abstract void drawGuiForeground(GuiGraphics guiGraphics, int mouseX, int mouseY);

    /**
     * Returns the width of the GUI.
     */
    protected abstract int getGuiSizeX();

    /**
     * Returns the height of the GUI.
     */
    protected abstract int getGuiSizeY();

    /**
     * Calculates the X position for the GUI to center it on the screen.
     */
    protected int getScreenX() {
        return (this.width - this.getGuiSizeX()) / 2;
    }

    /**
     * Calculates the Y position for the GUI to center it on the screen.
     */
    protected int getScreenY() {
        return (this.height - this.getGuiSizeY()) / 2;
    }

    /**
     * Determines if the screen can be closed with the inventory key.
     */
    protected abstract boolean canCloseWithInvKey();

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        // Render the screen background
        this.renderBackground(guiGraphics);

        // Draw the GUI background texture using ScreenHelper
        if (this.textureLocation != null) {
            RenderSystem.setShaderTexture(0, this.textureLocation);
            ScreenHelper.drawRect(0, 0, new ScreenRect(this.getScreenX(), this.getScreenY(), this.getGuiSizeX(), this.getGuiSizeY()), 0);
        }

        // Draw the custom background and foreground
        this.drawGuiBackground(guiGraphics, mouseX, mouseY);
        super.render(guiGraphics, mouseX, mouseY, partialTicks);
        this.drawGuiForeground(guiGraphics, mouseX, mouseY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.minecraft != null && this.canCloseWithInvKey() && keyCode == this.minecraft.options.keyInventory.getKey().getValue()) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
