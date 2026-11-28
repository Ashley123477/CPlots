package com.ashley.cplots.screen;

import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.ScreenBase;
import com.ashley.cplots.api.util.SmoothButton;
import com.ashley.cplots.api.util.helper.PlotKey;
import com.ashley.cplots.api.util.helper.RentType;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.packet.RentAcceptorPacket;
import com.ashley.cplots.registry.PacketRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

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
    private String validationError = "";
    private RentOptionsInput.Field invalidField;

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

        String key = fileKeyBox == null ? rentAcceptor.fileKey : fileKeyBox.getValue();
        String type = typeBox == null ? rentAcceptor.rentType : typeBox.getValue();
        fileKeyBox = initField(key, editBoxXOffset, editBoxYOffset, Math.max(PlotKey.MAX_LENGTH, key.length()));
        maxRentTimeBox = initField(maxRentTimeBox == null ? rentAcceptor.maxRentHours : maxRentTimeBox.getValue(), editBoxXOffset, editBoxYOffset + editBoxYSpace);
        costToFillRentTimeBox = initField(costToFillRentTimeBox == null ? rentAcceptor.costToFillRentTime : costToFillRentTimeBox.getValue(), editBoxXOffset, editBoxYOffset + (editBoxYSpace * 2));
        typeBox = initField(type, editBoxXOffset, editBoxYOffset + (editBoxYSpace * 3), Math.max(RentType.MAX_LENGTH, type.length()));

        autoResetPlotBtn = addRenderableWidget(new SmoothButton(getScreenX() + btnXOffset, getScreenY() + btnYOffset + (btnYSpace * 6), 50, Component.literal(getAutoResetPlotButtonKey()), (btn) -> toggleAutoPlotReset()));

        plotResetTimeBox = initField(plotResetTimeBox == null ? rentAcceptor.plotResetTimeSeconds : plotResetTimeBox.getValue(), editBoxXOffset, editBoxYOffset + (editBoxYSpace * 4));
        for (EditBox box : fields()) box.setResponder(value -> clearValidationError());
        if (invalidField != null && !validationError.isEmpty()) showValidationError(invalidField, validationError);
        else if (!PlotKey.validReference(fileKeyBox.getValue())) showValidationError(RentOptionsInput.Field.KEY,
                "Saved plot key is invalid or longer than " + PlotKey.MAX_LENGTH + " characters. Its full value is preserved; repair it before applying options.");
    }

    private EditBox initField (Object value, int x, int y) {
        return initField(value, x, y, 64);
    }

    private EditBox initField(Object value, int x, int y, int maxLength) {

        if (minecraft != null) {
            EditBox editBox = new EditBox(minecraft.font, getScreenX() + x - 20, getScreenY() + y - 7, 100, 12, Component.literal(""));
            addWidget(editBox);
            editBox.setMaxLength(maxLength);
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
        clearValidationError();
        try {
            var values = RentOptionsInput.parse(maxRentTimeBox.getValue(), costToFillRentTimeBox.getValue(),
                    typeBox.getValue(), fileKeyBox.getValue(), plotResetTimeBox.getValue());
            sendOptions(new RentAcceptorPacket("syncoptions", rentAcceptor.getBlockPos(), values.hours(), values.cost(),
                    values.type(), values.key(), values.resetSeconds()));
            // Normalize only a successfully validated submission. Invalid input stays visible and sends no packet.
            maxRentTimeBox.setValue(Float.toString(values.hours()));
            costToFillRentTimeBox.setValue(Long.toString(values.cost()));
            plotResetTimeBox.setValue(Integer.toString(values.resetSeconds()));
            fileKeyBox.setMaxLength(PlotKey.MAX_LENGTH);
            typeBox.setMaxLength(RentType.MAX_LENGTH);
        } catch (RentOptionsInput.Invalid invalid) {
            showValidationError(invalid.field(), invalid.getMessage());
        }
    }
    protected void sendOptions(RentAcceptorPacket packet) { PacketRegistry.CHANNEL.sendToServer(packet); }
    private EditBox[] fields() { return new EditBox[]{maxRentTimeBox,costToFillRentTimeBox,plotResetTimeBox,typeBox,fileKeyBox}; }
    private void clearValidationError() {
        validationError = "";
        invalidField = null;
        for (EditBox box : fields()) box.setTextColor(0xE0E0E0);
    }
    private void showValidationError(RentOptionsInput.Field field, String message) {
        validationError = message;
        invalidField = field;
        EditBox box = switch (field) {
            case HOURS -> maxRentTimeBox; case COST -> costToFillRentTimeBox; case RESET -> plotResetTimeBox;
            case TYPE -> typeBox; case KEY -> fileKeyBox;
        };
        box.setTextColor(0xFF5555);
        setFocused(box); box.setFocused(true);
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
        if (!validationError.isEmpty()) {
            int errorY = Math.max(6, getScreenY() - 120);
            for (var line : font.split(Component.literal(validationError), Math.max(80, Math.min(360, width - 16)))) {
                guiGraphics.drawString(font, line, (width - font.width(line)) / 2, errorY, 0xFF5555);
                errorY += font.lineHeight + 2;
            }
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {

        //Enter Key
        if (keyCode == 257 || keyCode == 335) {
            confirmEditBoxes();
            return true;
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
