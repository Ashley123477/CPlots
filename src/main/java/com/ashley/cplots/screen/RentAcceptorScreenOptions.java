package com.ashley.cplots.screen;

import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.ScreenBase;
import com.ashley.cplots.api.util.SmoothButton;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.packet.RentAcceptorPacket;
import com.ashley.cplots.registry.PacketRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class RentAcceptorScreenOptions extends ScreenBase {

    private final RentAcceptorBlockEntity rentAcceptor;

    private final SmoothButton[] regionRuleSetButtons;

    private EditBox fileKeyBox;
    private EditBox maxRentTimeBox;
    private EditBox costToFillRentTimeBox;
    private EditBox typeBox;

    private SmoothButton autoResetPlotBtn;
    private EditBox plotResetTimeBox;

    public RentAcceptorScreenOptions(Player player, InteractionHand hand, RentAcceptorBlockEntity rentAcceptor) {
        super(player, hand);
        this.rentAcceptor = rentAcceptor;
        regionRuleSetButtons = new SmoothButton[rentAcceptor.regionRuleSetOverride.ruleSets.length];
    }

    @Override
    protected void init() {
        super.init();

        int btnXOffset = -60;
        int btnYOffset = -58;
        int btnYSpace = 20;

        int editBoxXOffset = 30;
        int editBoxYOffset = -40;
        int editBoxYSpace = 30;

        for (int i = 0; i < regionRuleSetButtons.length; i++) {
            final int fi = i;
            regionRuleSetButtons[i] = addRenderableWidget(new SmoothButton(getScreenX() + btnXOffset, getScreenY() + btnYOffset + (btnYSpace * i), 50, Component.literal(getRuleButtonKey(i)), (btn) -> toggleRule(fi)));
        }

        fileKeyBox = initField(rentAcceptor.fileKey, editBoxXOffset, editBoxYOffset);
        maxRentTimeBox = initField(rentAcceptor.maxRentHours, editBoxXOffset, editBoxYOffset + editBoxYSpace);
        costToFillRentTimeBox = initField(rentAcceptor.costToFillRentTime, editBoxXOffset, editBoxYOffset + (editBoxYSpace * 2));
        typeBox = initField(rentAcceptor.rentType, editBoxXOffset, editBoxYOffset + (editBoxYSpace * 3));

        autoResetPlotBtn = addRenderableWidget(new SmoothButton(getScreenX() + btnXOffset, getScreenY() + btnYOffset + (btnYSpace * 6), 50, Component.literal(getAutoResetPlotButtonKey()), (btn) -> toggleAutoPlotReset()));

        plotResetTimeBox = initField(rentAcceptor.plotResetTimeSeconds, editBoxXOffset, editBoxYOffset + (editBoxYSpace * 4));
    }

    private EditBox initField (Object value, int x, int y) {

        if (minecraft != null) {
            EditBox editBox = new EditBox(minecraft.font, getScreenX() + x - 20, getScreenY() + y - 7, 100, 12, Component.literal(""));
            addWidget(editBox);
            editBox.setMaxLength(64);
            editBox.setValue("" + value);
            return editBox;
        }

        return null;
    }

    private String getRuleButtonKey(int ruleSetIndex) {

        RegionRuleSet.RuleOverrideType ruleOverrideType = rentAcceptor.regionRuleSetOverride.ruleSets[ruleSetIndex];

        return switch (ruleOverrideType) {
            case PREVENT -> "screen.regionprotector.btn.rule.prevent";
            case ALLOW -> "screen.regionprotector.btn.rule.allow";
            case OFF -> "screen.regionprotector.btn.rule.off";
        };
    }

    private String getAutoResetPlotButtonKey() {
        return rentAcceptor.autoPlotReset ? "screen.regionprotector.btn.true" : "screen.regionprotector.btn.false";
    }

    private void confirmEditBoxes() {

        float maxRentHours = parseFloat(maxRentTimeBox.getValue());
        long costToFill = parseLong(costToFillRentTimeBox.getValue());

        maxRentTimeBox.setValue("" + maxRentHours);
        costToFillRentTimeBox.setValue("" + costToFill);

        int plotResetTime = parseInteger(plotResetTimeBox.getValue());

        PacketRegistry.CHANNEL.sendToServer(new RentAcceptorPacket("syncoptions", rentAcceptor.getBlockPos(), maxRentHours, costToFill, typeBox.getValue(), fileKeyBox.getValue(), plotResetTime));
    }

    private int parseInteger(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException numberformatexception) {
            return 0;
        }
    }

    private long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException numberformatexception) {
            return 0;
        }
    }

    private float parseFloat(String value) {
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException e) {
            return 0.0f;
        }
    }


    private void toggleRule(int ruleSetIndex) {

        byte ruleOverrideIndex = rentAcceptor.regionRuleSetOverride.ruleSets[ruleSetIndex].getIndex();

        ruleOverrideIndex++;
        ruleOverrideIndex %= 3;

        rentAcceptor.regionRuleSetOverride.ruleSets[ruleSetIndex] = RegionRuleSet.RuleOverrideType.fromIndex(ruleOverrideIndex);
        PacketRegistry.CHANNEL.sendToServer(new RentAcceptorPacket("syncrule", rentAcceptor.getBlockPos(), ruleSetIndex, ruleOverrideIndex));
    }

    private void toggleAutoPlotReset() {
        rentAcceptor.autoPlotReset = !rentAcceptor.autoPlotReset;
        PacketRegistry.CHANNEL.sendToServer(new RentAcceptorPacket("syncautoplotreset", rentAcceptor.getBlockPos(), rentAcceptor.autoPlotReset));
    }

    @Override
    public void tick() {
        super.tick();

        regionRuleSetButtons[0].setMessage(Component.translatable(getRuleButtonKey(0)));
        regionRuleSetButtons[1].setMessage(Component.translatable(getRuleButtonKey(1)));
        regionRuleSetButtons[2].setMessage(Component.translatable(getRuleButtonKey(2)));

        regionRuleSetButtons[3].setMessage(Component.translatable(getRuleButtonKey(3)));
        regionRuleSetButtons[4].setMessage(Component.translatable(getRuleButtonKey(4)));
        regionRuleSetButtons[5].setMessage(Component.translatable(getRuleButtonKey(5)));

        maxRentTimeBox.tick();
        costToFillRentTimeBox.tick();
        typeBox.tick();
        fileKeyBox.tick();
        plotResetTimeBox.tick();

        autoResetPlotBtn.setMessage(Component.translatable(getAutoResetPlotButtonKey()));
    }

    @Override
    protected void drawGuiBackground(GuiGraphics guiGraphics, int mouseX, int mouseY) {}

    @Override
    protected void drawGuiForeground(GuiGraphics guiGraphics, int mouseX, int mouseY) {

        fileKeyBox.render(guiGraphics, mouseX, mouseY, 0);
        maxRentTimeBox.render(guiGraphics, mouseX, mouseY, 0);
        costToFillRentTimeBox.render(guiGraphics, mouseX, mouseY, 0);
        typeBox.render(guiGraphics, mouseX, mouseY, 0);
        plotResetTimeBox.render(guiGraphics, mouseX, mouseY, 0);

        int editBoxYOffset = 11;

        Component fileKeyText = Component.translatable("screen.rent_acceptor.txt.filekey");
        guiGraphics.drawString(minecraft.font, fileKeyText, fileKeyBox.getX(), fileKeyBox.getY() - editBoxYOffset, 0xFFFFFF);

        Component maxRentTicksText = Component.translatable("screen.rent_acceptor.txt.maxrenttime");
        guiGraphics.drawString(minecraft.font, maxRentTicksText, maxRentTimeBox.getX(), maxRentTimeBox.getY() - editBoxYOffset, 0xFFFFFF);

        Component costPerHourText = Component.translatable("screen.rent_acceptor.txt.costtofillrenttime");
        guiGraphics.drawString(minecraft.font, costPerHourText, costToFillRentTimeBox.getX(), costToFillRentTimeBox.getY() - editBoxYOffset, 0xFFFFFF);

        Component typeText = Component.translatable("screen.rent_acceptor.txt.type");
        guiGraphics.drawString(minecraft.font, typeText, typeBox.getX(), typeBox.getY() - editBoxYOffset, 0xFFFFFF);

        Component plotResetTime = Component.literal("Plot Reset Time (Seconds)");
        guiGraphics.drawString(minecraft.font, plotResetTime, plotResetTimeBox.getX(), plotResetTimeBox.getY() - editBoxYOffset, 0xFFFFFF);

        int buttonOffset = 4;

        Component blockBreakingText = Component.translatable("screen.regionprotector.txt.rule.blockbreaking");
        guiGraphics.drawString(minecraft.font, blockBreakingText, regionRuleSetButtons[0].getX() - minecraft.font.width(blockBreakingText) - buttonOffset, regionRuleSetButtons[0].getY() + buttonOffset, 0xFFFFFF);

        Component blockPlacingText = Component.translatable("screen.regionprotector.txt.rule.blockplacing");
        guiGraphics.drawString(minecraft.font, blockPlacingText, regionRuleSetButtons[1].getX() - minecraft.font.width(blockPlacingText) - buttonOffset, regionRuleSetButtons[1].getY() + buttonOffset, 0xFFFFFF);

        Component blockUsingText = Component.translatable("screen.regionprotector.txt.rule.blockusing");
        guiGraphics.drawString(minecraft.font, blockUsingText, regionRuleSetButtons[2].getX() - minecraft.font.width(blockUsingText) - buttonOffset, regionRuleSetButtons[2].getY() + buttonOffset, 0xFFFFFF);

        Component entityHurtingText = Component.translatable("screen.regionprotector.txt.rule.entityhurting");
        guiGraphics.drawString(minecraft.font, entityHurtingText, regionRuleSetButtons[3].getX() - minecraft.font.width(entityHurtingText) - buttonOffset, regionRuleSetButtons[3].getY() + buttonOffset, 0xFFFFFF);

        Component entityInteractingText = Component.translatable("screen.regionprotector.txt.rule.entityinteracting");
        guiGraphics.drawString(minecraft.font, entityInteractingText, regionRuleSetButtons[4].getX() - minecraft.font.width(entityInteractingText) - buttonOffset, regionRuleSetButtons[4].getY() + buttonOffset, 0xFFFFFF);

        Component pvpText = Component.translatable("screen.regionprotector.txt.rule.pvp");
        guiGraphics.drawString(minecraft.font, pvpText, regionRuleSetButtons[4].getX() - minecraft.font.width(pvpText) - buttonOffset, regionRuleSetButtons[5].getY() + buttonOffset, 0xFFFFFF);

        Component autoPlotResetText = Component.literal("Auto Plot Reset");
        guiGraphics.drawString(minecraft.font, autoPlotResetText, autoResetPlotBtn.getX() - minecraft.font.width(autoPlotResetText) - buttonOffset, autoResetPlotBtn.getY() + buttonOffset, 0xFFFFFF);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {

        //Enter Key
        if (keyCode == 257) {
            confirmEditBoxes();
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }


    @Override
    protected int getGuiSizeX() {
        return 0;
    }

    @Override
    protected int getGuiSizeY() {
        return 0;
    }

    @Override
    protected boolean canCloseWithInvKey() {
        return !typeBox.isFocused() && !fileKeyBox.isFocused();
    }

    @Override
    public boolean isPauseScreen () {
        return false;
    }
}