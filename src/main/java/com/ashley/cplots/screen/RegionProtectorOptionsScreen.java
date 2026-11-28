package com.ashley.cplots.screen;

import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.api.util.ScreenBase;
import com.ashley.cplots.api.util.SmoothButton;
import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import com.ashley.cplots.packet.RegionProtectorPacket;
import com.ashley.cplots.registry.PacketRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.Date;
import static com.ashley.cplots.screen.GeometryOptionsInput.Field.*;

@OnlyIn(Dist.CLIENT)
public class RegionProtectorOptionsScreen extends ScreenBase {

    private final RegionProtectorBlockEntity regionProtector;

    private final SmoothButton[] regionRuleSetBtns;

    private EditBox priorityBox;
    private SmoothButton globalBtn;

    private EditBox regionOffsetXBox;
    private EditBox regionOffsetYBox;
    private EditBox regionOffsetZBox;

    private EditBox regionSizeXBox;
    private EditBox regionSizeYBox;
    private EditBox regionSizeZBox;

    private SmoothButton regionTypeBtn;
    private final GeometryOptionsEditor editor = new GeometryOptionsEditor();

    public RegionProtectorOptionsScreen(Player player, InteractionHand hand, RegionProtectorBlockEntity regionProtector) {
        super(player, hand);
        this.regionProtector = regionProtector;
        regionRuleSetBtns = new SmoothButton[regionProtector.profile.getRuleSet().ruleSets.length];
    }

    @Override
    protected void init() {
        super.init();

        int btnXOffset = -60;
        int btnYOffset = -58;
        int btnYSpace = 20;

        int editBoxXOffset = 30;
        int editBoxYOffset = -9;
        int editBoxXSpace = 45;
        int editBoxYSpace = 30;

        regionTypeBtn = addRenderableWidget(new SmoothButton(getScreenX(), getScreenY() - 80, 75, getRegionTypeButtonKey(), (btn) -> toggleRegionType()));

        for (int i = 0; i < regionRuleSetBtns.length; i++) {
            final int fi = i;
            regionRuleSetBtns[i] = addRenderableWidget(new SmoothButton(getScreenX() + btnXOffset, getScreenY() + btnYOffset + (btnYSpace * i), 50, getRuleButtonKey(i), (btn) -> toggleRule(fi)));
        }

        priorityBox = initField(PRIORITY, regionProtector.profile.getPriority(), editBoxXOffset, editBoxYOffset - editBoxYSpace);
        globalBtn = addRenderableWidget(new SmoothButton(getScreenX() + editBoxXOffset - 21, getScreenY() + editBoxYOffset - 7, 50, getGlobalButtonKey(), (btn) -> toggleGlobal()));

        regionOffsetXBox = initField(OFFSET_X, regionProtector.profile.getOffset().getX(), editBoxXOffset, editBoxYOffset + editBoxYSpace);
        regionOffsetYBox = initField(OFFSET_Y, regionProtector.profile.getOffset().getY(), editBoxXOffset + editBoxXSpace, editBoxYOffset + editBoxYSpace);
        regionOffsetZBox = initField(OFFSET_Z, regionProtector.profile.getOffset().getZ(), editBoxXOffset + editBoxXSpace * 2, editBoxYOffset + editBoxYSpace);

        regionSizeXBox = initField(SIZE_X, regionProtector.profile.getSize().getX(), editBoxXOffset, editBoxYOffset + editBoxYSpace * 2);
        regionSizeYBox = initField(SIZE_Y, regionProtector.profile.getSize().getY(), editBoxXOffset + editBoxXSpace, editBoxYOffset + editBoxYSpace * 2);
        regionSizeZBox = initField(SIZE_Z, regionProtector.profile.getSize().getZ(), editBoxXOffset + editBoxXSpace * 2, editBoxYOffset + editBoxYSpace * 2);

        SmoothButton savePlotBtn = addRenderableWidget(new SmoothButton((getScreenX() - 35) - 40, getScreenY() + 65, 70, Component.translatable("screen.regionprotector.btn.saveplot"), (btn) -> savePlot()));
        SmoothButton loadPlotBtn = addRenderableWidget(new SmoothButton((getScreenX() - 35) + 40, getScreenY() + 65, 70, Component.translatable("screen.regionprotector.btn.loadplot"), (btn) -> loadPlot()));
        editor.restoreFocus(this::setFocused);
    }

    private EditBox initField(GeometryOptionsInput.Field field, int value, int x, int y) {

        if (minecraft != null) {
            EditBox editBox = new EditBox(minecraft.font, getScreenX() + x - 20, getScreenY() + y - 7, 40, 12, Component.literal(""));
            addWidget(editBox);
            return editor.register(field, editBox, value);
        }

        return null;
    }

    private Component getRuleButtonKey(int ruleSetIndex) {
        RegionRuleSet.RuleOverrideType ruleOverrideType = regionProtector.profile.getRuleSet().ruleSets[ruleSetIndex];
        return Component.translatable("screen.regionprotector.btn.rule." + ruleOverrideType.getName());
    }


    private Component getGlobalButtonKey() {
        return Component.translatable(
                regionProtector.profile.isGlobal() ?
                        "screen.regionprotector.btn.true" :
                        "screen.regionprotector.btn.false"
        );
    }

    private Component getRegionTypeButtonKey() {
        return Component.translatable("screen.regionprotector.btn.regiontype." + regionProtector.profile.getType().getName());
    }


    private void confirmEditBoxes() {
        editor.clearError();
        try {
            var values = GeometryOptionsInput.parse(regionProtector.getLevel(), regionProtector.getBlockPos(),
                    editor.geometry(), priorityBox.getValue(), false);
            sendOptions(new RegionProtectorPacket("synclocations", regionProtector.getBlockPos(), values.offset(), values.size()));
            sendOptions(new RegionProtectorPacket("syncpriority", regionProtector.getBlockPos(), values.priority()));
            editor.normalize(values);
        } catch (GeometryOptionsInput.Invalid invalid) {
            editor.showError(invalid, this::setFocused);
        }
    }
    protected void sendOptions(RegionProtectorPacket packet) { PacketRegistry.CHANNEL.sendToServer(packet); }

    private void toggleRule(int ruleSetIndex) {

        byte ruleOverrideIndex = regionProtector.profile.getRuleSet().ruleSets[ruleSetIndex].getIndex();

        ruleOverrideIndex++;
        ruleOverrideIndex %= 3;

        regionProtector.profile.getRuleSet().ruleSets[ruleSetIndex] = RegionRuleSet.RuleOverrideType.fromIndex(ruleOverrideIndex);
        PacketRegistry.CHANNEL.sendToServer(new RegionProtectorPacket("syncrule", regionProtector.getBlockPos(), ruleSetIndex, ruleOverrideIndex));
    }

    private void toggleGlobal() {

        final boolean newValue = !regionProtector.profile.isGlobal();

        regionProtector.profile.setGlobal(newValue);
        PacketRegistry.CHANNEL.sendToServer(new RegionProtectorPacket("syncglobal", regionProtector.getBlockPos(), newValue, 0));
    }

    private void toggleRegionType() {

        int regionTypeIndex = regionProtector.profile.getType().getIndex();

        regionTypeIndex++;
        regionTypeIndex %= 3;

        regionProtector.profile.setType(RegionProfile.Type.fromIndex(regionTypeIndex));
        PacketRegistry.CHANNEL.sendToServer(new RegionProtectorPacket("syncregiontype", regionProtector.getBlockPos(), false, regionTypeIndex));
    }

    private void savePlot() {
        PacketRegistry.CHANNEL.sendToServer(new RegionProtectorPacket("saveplot", regionProtector.getBlockPos()));
    }

    private void loadPlot() {
        PacketRegistry.CHANNEL.sendToServer(new RegionProtectorPacket("loadplot", regionProtector.getBlockPos()));
    }

    @Override
    public void tick() {
        super.tick();

        regionRuleSetBtns[0].setMessage((getRuleButtonKey(0)));
        regionRuleSetBtns[1].setMessage((getRuleButtonKey(1)));
        regionRuleSetBtns[2].setMessage((getRuleButtonKey(2)));

        regionRuleSetBtns[3].setMessage((getRuleButtonKey(3)));
        regionRuleSetBtns[4].setMessage((getRuleButtonKey(4)));
        regionRuleSetBtns[5].setMessage((getRuleButtonKey(5)));

        globalBtn.setMessage(getGlobalButtonKey());

        regionTypeBtn.setMessage(getRegionTypeButtonKey());
    }

    @Override
    protected void drawGuiBackground(GuiGraphics guiGraphics, int mouseX, int mouseY) {
    }

    @Override
    protected void drawGuiForeground (GuiGraphics guiGraphics,int mouseX, int mouseY){


            int editBoxYOffset = 11;
            int buttonOffset = 4;

            if (!regionProtector.profile.isGlobal()) {

                regionOffsetXBox.render(guiGraphics, mouseX, mouseY, 0);
                regionOffsetYBox.render(guiGraphics, mouseX, mouseY, 0);
                regionOffsetZBox.render(guiGraphics, mouseX, mouseY, 0);

                regionSizeXBox.render(guiGraphics, mouseX, mouseY, 0);
                regionSizeYBox.render(guiGraphics, mouseX, mouseY, 0);
                regionSizeZBox.render(guiGraphics, mouseX, mouseY, 0);

                Component regionOffsetText = Component.translatable("screen.regionprotector.txt.regionoffset");
                guiGraphics.drawString(minecraft.font, regionOffsetText, regionOffsetXBox.getX(), regionOffsetXBox.getY() - editBoxYOffset, 0xFFFFFF);

                Component regionEdgeText = Component.translatable("screen.regionprotector.txt.regionsize");
                guiGraphics.drawString(minecraft.font, regionEdgeText, regionSizeXBox.getX(), regionSizeXBox.getY() - editBoxYOffset, 0xFFFFFF);
            }

            priorityBox.render(guiGraphics, mouseX, mouseY, 0);

            Component priorityText = Component.translatable("screen.regionprotector.txt.priority");
            guiGraphics.drawString(minecraft.font, priorityText, priorityBox.getX(), priorityBox.getY() - editBoxYOffset, 0xFFFFFF);

            Component globalText = Component.translatable("screen.regionprotector.txt.global");
            guiGraphics.drawString(minecraft.font, globalText, globalBtn.getX(), globalBtn.getY() - editBoxYOffset, 0xFFFFFF);

            Component blockBreakingText = Component.translatable("screen.regionprotector.txt.rule.blockbreaking");
            guiGraphics.drawString(minecraft.font, blockBreakingText, regionRuleSetBtns[0].getX() - minecraft.font.width(blockBreakingText) - buttonOffset, regionRuleSetBtns[0].getY() + buttonOffset, 0xFFFFFF);

            Component blockPlacingText = Component.translatable("screen.regionprotector.txt.rule.blockplacing");
            guiGraphics.drawString(minecraft.font, blockPlacingText, regionRuleSetBtns[1].getX() - minecraft.font.width(blockPlacingText) - buttonOffset, regionRuleSetBtns[1].getY() + buttonOffset, 0xFFFFFF);

            Component blockUsingText = Component.translatable("screen.regionprotector.txt.rule.blockusing");
            guiGraphics.drawString(minecraft.font, blockUsingText, regionRuleSetBtns[2].getX() - minecraft.font.width(blockUsingText) - buttonOffset, regionRuleSetBtns[2].getY() + buttonOffset, 0xFFFFFF);

            Component entityHurtingText = Component.translatable("screen.regionprotector.txt.rule.entityhurting");
            guiGraphics.drawString(minecraft.font, entityHurtingText, regionRuleSetBtns[3].getX() - minecraft.font.width(entityHurtingText) - buttonOffset, regionRuleSetBtns[3].getY() + buttonOffset, 0xFFFFFF);

            Component entityInteractingText = Component.translatable("screen.regionprotector.txt.rule.entityinteracting");
            guiGraphics.drawString(minecraft.font, entityInteractingText, regionRuleSetBtns[4].getX() - minecraft.font.width(entityInteractingText) - buttonOffset, regionRuleSetBtns[4].getY() + buttonOffset, 0xFFFFFF);

            Component pvpTxt = Component.translatable("screen.regionprotector.txt.rule.pvp");
            guiGraphics.drawString(minecraft.font, pvpTxt, regionRuleSetBtns[5].getX() - minecraft.font.width(pvpTxt) - buttonOffset, regionRuleSetBtns[5].getY() + buttonOffset, 0xFFFFFF);

            Component regionTxt = Component.translatable("screen.regionprotector.txt.regiontype");
            guiGraphics.drawString(minecraft.font, regionTxt, regionTypeBtn.getX() - minecraft.font.width(regionTxt) - buttonOffset, regionTypeBtn.getY() + buttonOffset, 0xFFFFFF);

            if (regionProtector.lastSaveTime != 0) {
                Date date = new Date(regionProtector.lastSaveTime);
                Component lastSaveText = Component.literal("Last Save: " + date.toString());
                guiGraphics.drawString(minecraft.font, lastSaveText, getScreenX() - (minecraft.font.width(lastSaveText) / 2), getScreenY() + 85, 0xFFFFFF);
            }
            editor.renderError(guiGraphics, font, width, Math.max(6, getScreenY() - 120));
        }

        @Override
        public boolean keyPressed ( int keyCode, int scanCode, int modifiers){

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
        return true;
    }

    @Override
    public boolean isPauseScreen () {
        return false;
    }
}
