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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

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
        regionOffsetXBox = initField(mineGenerator.getRegionOffset().getX(), centerX - editBoxXSpace, centerY - editBoxYSpace * 2);
        regionOffsetYBox = initField(mineGenerator.getRegionOffset().getY(), centerX, centerY - editBoxYSpace * 2);
        regionOffsetZBox = initField(mineGenerator.getRegionOffset().getZ(), centerX + editBoxXSpace, centerY - editBoxYSpace * 2);

        regionSizeXBox = initField(mineGenerator.getRegionSize().getX(), centerX - editBoxXSpace, centerY);
        regionSizeYBox = initField(mineGenerator.getRegionSize().getY(), centerX, centerY);
        regionSizeZBox = initField(mineGenerator.getRegionSize().getZ(), centerX + editBoxXSpace, centerY);

        // Place the toggle button directly below the last row of EditBoxes
        outerLayerToggle = addRenderableWidget(new SmoothButton(
                centerX - 66, // Center horizontally
                centerY + editBoxYSpace * 2 - 5, // Position below the last row
                80, // Button width
                Component.translatable(getOuterLayerToggleKey()), // Set the initial label
                (btn) -> toggleOuterLayer() // Assign the toggle action
        ));
    }

    private EditBox initField(int value, int x, int y) {
        if (minecraft != null) {
            // Adjust the width and height to make the boxes smaller
            int boxWidth = 30; // Width of the EditBox
            int boxHeight = 14; // Height of the EditBox

            // Create the EditBox with its position, dimensions, and empty tooltip
            EditBox editBox = new EditBox(minecraft.font, x - boxWidth / 2, y - boxHeight / 2, boxWidth, boxHeight, CommonComponents.EMPTY);

            // Set properties for the EditBox
            editBox.setMaxLength(15); // Limit the text length
            editBox.setValue(String.valueOf(value)); // Set the initial value

            // Add the EditBox to the screen so it gets rendered
            addWidget(editBox);

            return editBox; // Return the initialized EditBox
        }
        return null; // Return null if the EditBox couldn't be created
    }

    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        this.init(minecraft, width, height); // Recalculate positions on resize
    }


    private String getOuterLayerToggleKey() {
        System.out.println("Outer Layer State: " + mineGenerator.hasOuterLayer());
        return mineGenerator.hasOuterLayer() ? "screen.regionprotector.btn.true" : "screen.regionprotector.btn.false";
    }



    private void toggleOuterLayer() {
        // Toggle the state
        boolean newValue = !mineGenerator.hasOuterLayer();
        mineGenerator.setHasOuterLayer(newValue);

        // Retrieve the current values from the text boxes
        int offsetX = parseInteger(regionOffsetXBox.getValue());
        int offsetY = parseInteger(regionOffsetYBox.getValue());
        int offsetZ = parseInteger(regionOffsetZBox.getValue());

        int sizeX = parseInteger(regionSizeXBox.getValue());
        int sizeY = parseInteger(regionSizeYBox.getValue());
        int sizeZ = parseInteger(regionSizeZBox.getValue());

        // Send the updated state and region data to the server
        PacketRegistry.CHANNEL.sendToServer(
                new MineGeneratorPacket(
                        "syncouterlayer",
                        mineGenerator.getBlockPos(),
                        new BlockPos(offsetX, offsetY, offsetZ),
                        new BlockPos(sizeX, sizeY, sizeZ),
                        newValue
                )
        );
    }



    private void confirmEditBoxes() {
        int offsetX = parseInteger(regionOffsetXBox.getValue());
        int offsetY = parseInteger(regionOffsetYBox.getValue());
        int offsetZ = parseInteger(regionOffsetZBox.getValue());

        int sizeX = parseInteger(regionSizeXBox.getValue());
        int sizeY = parseInteger(regionSizeYBox.getValue());
        int sizeZ = parseInteger(regionSizeZBox.getValue());

        // Send updated values to the server
        PacketRegistry.CHANNEL.sendToServer(
                new MineGeneratorPacket(
                        "syncregion",
                        mineGenerator.getBlockPos(),
                        new BlockPos(offsetX, offsetY, offsetZ),
                        new BlockPos(sizeX, sizeY, sizeZ),
                        mineGenerator.hasOuterLayer()
                )
        );
    }


    private int parseInteger(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private BlockPos lastRegionOffset = null;
    private BlockPos lastRegionSize = null;

    @Override
    public void tick() {
        super.tick();

        // Prevent overwriting while the user is typing
        if (!regionOffsetXBox.isFocused() && !regionOffsetYBox.isFocused() && !regionOffsetZBox.isFocused()) {
            if (lastRegionOffset == null || !lastRegionOffset.equals(mineGenerator.getRegionOffset())) {
                regionOffsetXBox.setValue(String.valueOf(mineGenerator.getRegionOffset().getX()));
                regionOffsetYBox.setValue(String.valueOf(mineGenerator.getRegionOffset().getY()));
                regionOffsetZBox.setValue(String.valueOf(mineGenerator.getRegionOffset().getZ()));
                lastRegionOffset = mineGenerator.getRegionOffset();
            }
        }

        if (!regionSizeXBox.isFocused() && !regionSizeYBox.isFocused() && !regionSizeZBox.isFocused()) {
            if (lastRegionSize == null || !lastRegionSize.equals(mineGenerator.getRegionSize())) {
                regionSizeXBox.setValue(String.valueOf(mineGenerator.getRegionSize().getX()));
                regionSizeYBox.setValue(String.valueOf(mineGenerator.getRegionSize().getY()));
                regionSizeZBox.setValue(String.valueOf(mineGenerator.getRegionSize().getZ()));
                lastRegionSize = mineGenerator.getRegionSize();
            }
        }

        regionOffsetXBox.tick();
        regionOffsetYBox.tick();
        regionOffsetZBox.tick();

        regionSizeXBox.tick();
        regionSizeYBox.tick();
        regionSizeZBox.tick();

        outerLayerToggle.setMessage(Component.translatable(getOuterLayerToggleKey()));
    }


    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics); // Render the screen background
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
        else if (keyCode == 257) {
            confirmEditBoxes();
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
