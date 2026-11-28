package com.ashley.cplots.screen;

import com.ashley.cplots.api.util.ScreenBase;
import com.ashley.cplots.api.util.SmoothButton;
import com.ashley.cplots.block.entity.MineGeneratorBlockEntity;
import com.ashley.cplots.packet.MineGeneratorPacket;
import com.ashley.cplots.registry.PacketRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import static com.ashley.cplots.screen.GeometryOptionsInput.Field.*;

@OnlyIn(Dist.CLIENT)
public class MineGeneratorScreenOptions extends ScreenBase {

    private final MineGeneratorBlockEntity mineGenerator;

    private EditBox regionOffsetXBox;
    private EditBox regionOffsetYBox;
    private EditBox regionOffsetZBox;

    private EditBox regionSizeXBox;
    private EditBox regionSizeYBox;
    private EditBox regionSizeZBox;

    private SmoothButton outerLayerToggle;
    private final GeometryOptionsEditor editor = new GeometryOptionsEditor();

    public MineGeneratorScreenOptions(Player player, InteractionHand hand, MineGeneratorBlockEntity mineGenerator) {
        super(player, hand);
        this.mineGenerator = mineGenerator;
    }

    @Override
    protected void init() {
        super.init();

        // Calculate the center of the GUI
        int centerX = getScreenX() + getGuiSizeX() / 2;
        int centerY = getScreenY() + getGuiSizeY() / 2;

        // Define spacing between boxes
        int editBoxXSpace = 50; // Horizontal spacing
        int editBoxYSpace = 15; // Vertical spacing

        // Initialize the EditBoxes relative to the center
        regionOffsetXBox = initField(OFFSET_X, mineGenerator.getRegionOffset().getX(), centerX - editBoxXSpace, centerY - editBoxYSpace * 2);
        regionOffsetYBox = initField(OFFSET_Y, mineGenerator.getRegionOffset().getY(), centerX, centerY - editBoxYSpace * 2);
        regionOffsetZBox = initField(OFFSET_Z, mineGenerator.getRegionOffset().getZ(), centerX + editBoxXSpace, centerY - editBoxYSpace * 2);

        regionSizeXBox = initField(SIZE_X, mineGenerator.getRegionSize().getX(), centerX - editBoxXSpace, centerY);
        regionSizeYBox = initField(SIZE_Y, mineGenerator.getRegionSize().getY(), centerX, centerY);
        regionSizeZBox = initField(SIZE_Z, mineGenerator.getRegionSize().getZ(), centerX + editBoxXSpace, centerY);

        // Place the toggle button directly below the last row of EditBoxes
        outerLayerToggle = addRenderableWidget(new SmoothButton(
                centerX - 66, // Center horizontally
                centerY + editBoxYSpace * 2 - 5, // Position below the last row
                80, // Button width
                Component.translatable(getOuterLayerToggleKey()), // Set the initial label
                (btn) -> toggleOuterLayer() // Assign the toggle action
        ));
        editor.restoreFocus(this::setFocused);
    }

    private EditBox initField(GeometryOptionsInput.Field field, int value, int x, int y) {
        if (minecraft != null) {
            // Adjust the width and height to make the boxes smaller
            int boxWidth = 30; // Width of the EditBox
            int boxHeight = 14; // Height of the EditBox

            // Create the EditBox with its position, dimensions, and empty tooltip
            EditBox editBox = new EditBox(minecraft.font, x - boxWidth / 2, y - boxHeight / 2, boxWidth, boxHeight, CommonComponents.EMPTY);

            // Add the EditBox to the screen so it gets rendered
            addWidget(editBox);

            return editor.register(field, editBox, value);
        }
        return null; // Return null if the EditBox couldn't be created
    }

    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        this.init(minecraft, width, height); // Recalculate positions on resize
    }


    private String getOuterLayerToggleKey() {
        return mineGenerator.hasOuterLayer() ? "screen.regionprotector.btn.true" : "screen.regionprotector.btn.false";
    }



    private void toggleOuterLayer() {
        submit(true);
    }



    private void confirmEditBoxes() {
        submit(false);
    }
    private void submit(boolean toggleShell) {
        editor.clearError();
        try {
            var values = GeometryOptionsInput.parse(mineGenerator.getLevel(), mineGenerator.getBlockPos(),
                    editor.geometry(), null, true);
            boolean shell = toggleShell ? !mineGenerator.hasOuterLayer() : mineGenerator.hasOuterLayer();
            sendOptions(new MineGeneratorPacket(toggleShell ? "syncouterlayer" : "syncregion",
                    mineGenerator.getBlockPos(), values.offset(), values.size(), shell));
            if (toggleShell) mineGenerator.setHasOuterLayer(shell);
            editor.normalize(values);
        } catch (GeometryOptionsInput.Invalid invalid) {
            editor.showError(invalid, this::setFocused);
        }
    }
    protected void sendOptions(MineGeneratorPacket packet) { PacketRegistry.CHANNEL.sendToServer(packet); }

    @Override
    public void tick() {
        super.tick();

        editor.refresh(OFFSET_X, mineGenerator.getRegionOffset().getX());
        editor.refresh(OFFSET_Y, mineGenerator.getRegionOffset().getY());
        editor.refresh(OFFSET_Z, mineGenerator.getRegionOffset().getZ());
        editor.refresh(SIZE_X, mineGenerator.getRegionSize().getX());
        editor.refresh(SIZE_Y, mineGenerator.getRegionSize().getY());
        editor.refresh(SIZE_Z, mineGenerator.getRegionSize().getZ());

        outerLayerToggle.setMessage(Component.translatable(getOuterLayerToggleKey()));
    }


    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick); // Render the screen background
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        // Render the EditBoxes
        regionOffsetXBox.render(guiGraphics, mouseX, mouseY, partialTick);
        regionOffsetYBox.render(guiGraphics, mouseX, mouseY, partialTick);
        regionOffsetZBox.render(guiGraphics, mouseX, mouseY, partialTick);

        regionSizeXBox.render(guiGraphics, mouseX, mouseY, partialTick);
        regionSizeYBox.render(guiGraphics, mouseX, mouseY, partialTick);
        regionSizeZBox.render(guiGraphics, mouseX, mouseY, partialTick);

        // Render additional text (labels)
        int editBoxYOffset = 11; // Offset for label position above EditBox
        guiGraphics.drawString(minecraft.font, Component.translatable("screen.regionprotector.txt.regionoffset"), regionOffsetXBox.getX(), regionOffsetXBox.getY() - editBoxYOffset, 0xFFFFFF, false);
        guiGraphics.drawString(minecraft.font, Component.translatable("screen.regionprotector.txt.regionsize"), regionSizeXBox.getX(), regionSizeXBox.getY() - editBoxYOffset, 0xFFFFFF, false);
        guiGraphics.drawString(minecraft.font, Component.translatable("screen.minegenerator.txt.outerlayer"), outerLayerToggle.getX(), outerLayerToggle.getY() - editBoxYOffset, 0xFFFFFF, false);
        editor.renderError(guiGraphics, font, width, Math.max(6, height / 2 - 100));
    }

    @Override
    protected void drawGuiBackground(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        // Add custom background rendering logic here
    }

    @Override
    protected void drawGuiForeground(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        // Add custom foreground rendering logic here
    }

    @Override
    protected int getGuiSizeX() {
        return 200; // Example width
    }

    @Override
    protected int getGuiSizeY() {
        return 150; // Example height
    }

    @Override
    protected boolean canCloseWithInvKey() {
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {

        //Escape Key
        if (keyCode == 256) {
            minecraft.player.closeContainer();
        }

        //Enter Key
        else if (keyCode == 257 || keyCode == 335) {
            confirmEditBoxes();
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
