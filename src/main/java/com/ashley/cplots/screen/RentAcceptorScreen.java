package com.ashley.cplots.screen;

import com.ashley.ceconomynextgen.api.currency.CurrencyHelper;
import com.ashley.ceconomynextgen.api.currency.inventory.BlockCurrencyInventory;
import com.ashley.ceconomynextgen.item.WalletItem;
import com.ashley.cplots.api.util.RentAcceptorWrapper;
import com.ashley.cplots.api.util.ScreenContainerBase;
import com.ashley.cplots.api.util.SmoothButton;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.packet.CalculateRentAcceptorCountPacket;
import com.ashley.cplots.packet.CalculateRentAcceptorLimitPacket;
import com.ashley.cplots.packet.RentAcceptorPacket;
import com.ashley.cplots.registry.PacketRegistry;
import com.ashley.cplots.screen.menu.RentAcceptorMenu;
import com.calemi.ccore.api.general.helper.MathHelper;
import com.calemi.ccore.api.general.helper.ScreenHelper;
import com.calemi.ccore.api.screen.ScreenRect;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;
import java.util.Optional;

@OnlyIn(Dist.CLIENT)
public class RentAcceptorScreen extends ScreenContainerBase<RentAcceptorMenu> {

    ResourceLocation TooltipTexture = new ResourceLocation("cplots", "textures/gui/tooltip.png");

    private final RentAcceptorBlockEntity rentAcceptor;

    private SmoothButton loadPlotBtn;

    public int typeCount = -1;
    public int typeLimit = -1;

    public String teamName = "";
    private String warningMessage = "";
    private long warningMessageTimeout = 0;

    public RentAcceptorScreen(RentAcceptorMenu menu, Inventory playerInv, Component useless) {
        super(menu, playerInv, menu.getBlockEntity().getDisplayName());
        textureLocation = new ResourceLocation(CPlotsRef.MOD_ID, "textures/gui/rent_acceptor.png");

        if (menu.getBlockEntity() instanceof RentAcceptorWrapper wrapper) {
            rentAcceptor = wrapper.getRentAcceptor();
        } else {
            throw new IllegalStateException("Block entity is not an instance of RentAcceptorWrapper!");
        }

        inventoryLabelY = Integer.MAX_VALUE;
        imageHeight = 136;
    }


    @Override
    protected void init() {
        super.init();

        addRenderableWidget(new SmoothButton(getScreenX() + 8, getScreenY() + 17, 70, Component.translatable("screen.rent_acceptor.btn.payrent"), (btn) -> payRent()));
        addRenderableWidget(new SmoothButton(getScreenX() + 98, getScreenY() + 17, 70, Component.translatable("screen.rent_acceptor.btn.stoprent"), (btn) -> stopRent()));

        loadPlotBtn = addRenderableWidget(new SmoothButton(getScreenX() + (getXSize() / 2) - 35, getScreenY() + 145, 70, Component.translatable("screen.rent_acceptor.btn.loadplot"), (btn) -> loadPlot()));

        calculateCount();
        calculateLimit();
    }

    @Override
    protected void containerTick() {
        super.containerTick();

        if (Minecraft.getInstance().level.getGameTime() % 20 == 0) {
            calculateCount();
            calculateLimit();
        }
    }

    private void payRent() {

        if (typeCount == -1 || typeLimit == -1) {
            return;
        }

        PacketRegistry.CHANNEL.sendToServer(new RentAcceptorPacket("payRent", rentAcceptor.getBlockPos(), 0, 0, "", "", 0));
    }

    private void stopRent () {

        rentAcceptor.emptyRentTime();
        PacketRegistry.CHANNEL.sendToServer(new RentAcceptorPacket("stoprent", rentAcceptor.getBlockPos()));
    }

    private void loadPlot() {
        PacketRegistry.CHANNEL.sendToServer(new RentAcceptorPacket("loadplot", rentAcceptor.getBlockPos()));
    }

    private void calculateCount()  {
        PacketRegistry.CHANNEL.sendToServer(new CalculateRentAcceptorCountPacket(rentAcceptor.rentType));
    }

    private void calculateLimit()  {
        if (rentAcceptor != null && rentAcceptor.rentType != null) {
        PacketRegistry.CHANNEL.sendToServer(new CalculateRentAcceptorLimitPacket(rentAcceptor.rentType));
        } else {
            System.out.println("Error: rentAcceptor or rentType is null.");
        }
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(guiGraphics, partialTick, mouseX, mouseY);

        // Time Left Bar
        guiGraphics.pose().pushPose(); // Using pose stack from GuiGraphics
        RenderSystem.setShaderTexture(0, textureLocation);

        ScreenRect rectTimeLeft = new ScreenRect(
                getScreenX() + 8,
                getScreenY() + 40,
                MathHelper.scaleInt(rentAcceptor.getRemainingRentSeconds(), Math.round(rentAcceptor.getMaxRentSeconds()), 161),
                7
        );

        ScreenHelper.drawRect(0, 136, rectTimeLeft, 0);

        guiGraphics.pose().popPose(); // Using pose stack from GuiGraphics
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        //==============================Gui Warning Message===========================================================\\
        if (!warningMessage.isEmpty() && System.currentTimeMillis() < warningMessageTimeout) {
            int x = getScreenX() + (getXSize() / 2) - (minecraft.font.width(warningMessage) / 2);
            int y = getScreenY() - 15;
            guiGraphics.drawString(minecraft.font, warningMessage, x, y, 0xFFFF5555, false);
        } else if (System.currentTimeMillis() >= warningMessageTimeout) {
            warningMessage = "";  // Clear the message after 5 seconds
        }
        //============================================================================================================\\

        // Use GuiGraphics for centered string drawing
        ScreenHelper.drawCenteredString(guiGraphics.pose(), getScreenX() + getXSize() / 2, getScreenY() - 10, 0, 0xFFFFFF, Component.literal(rentAcceptor.rentType + ": " + typeCount + " / " + typeLimit));


        if (rentAcceptor.autoPlotReset && rentAcceptor.getTimeUntilPlotReset() > 0 && rentAcceptor.getTimeUntilPlotReset() < rentAcceptor.plotResetTimeSeconds) {
            loadPlotBtn.visible = true;
            ScreenHelper.drawCenteredString(guiGraphics.pose(), getScreenX() + getXSize() / 2, getScreenY() - 20, 0, 0xFFFFFF, Component.literal("Plot will reset in: " + rentAcceptor.getFormattedTime(rentAcceptor.getTimeUntilPlotReset())));
        } else {
            loadPlotBtn.visible = false;
        }

        if (!rentAcceptor.residentTeamName.isEmpty()) {
            guiGraphics.pose().pushPose();
            RenderSystem.setShaderTexture(0, textureLocation);

            int nameSize = minecraft.font.width(rentAcceptor.residentTeamName) + 8;
            ScreenRect rectTimeLeft = new ScreenRect(
                    getScreenX() + (getXSize() / 2) - (nameSize / 2),
                    getScreenY() + getYSize(),
                    nameSize,
                    11
            );

            ScreenHelper.drawExpandableRect(0, 143, rectTimeLeft, 160, 11, 0);
            guiGraphics.pose().popPose();
// Check for #uuid in regionteam and clear it from resident team tab
            String teamName = rentAcceptor.residentTeamName;
            if (teamName.contains("#")) {
                teamName = teamName.split("#")[0]; // Get everything before the "#"
            }

// Replace underscores with spaces
            teamName = teamName.replace("_", " ");

            guiGraphics.drawString(
                    minecraft.font,
                    teamName,
                    getScreenX() + getXSize() / 2 - (minecraft.font.width(teamName) / 2),
                    getScreenY() + getYSize() + 1,
                    4210752,  // Color code for the text
                    false
            );
        }

        MutableComponent currentCurrency = Component.literal("");

        ItemStack walletStack = CurrencyHelper.getCurrentWallet(Minecraft.getInstance().player);
        long currencyAmount = CurrencyHelper.readFromNBT(walletStack.getOrCreateTag());

        if (!walletStack.isEmpty() && walletStack.getItem() instanceof WalletItem wallet) {
            currentCurrency.append("Wallet: ").append(CurrencyHelper.formatCurrency(currencyAmount, true));

        } else if (rentAcceptor.getBank() != null && rentAcceptor.getBank().getCurrencyInventory() != null) {
            long bankCurrency = rentAcceptor.getBank().getCurrencyInventory().getCurrency();
            currentCurrency.append("Bank: ").append(CurrencyHelper.formatCurrency(bankCurrency, true));

        } else {
            currentCurrency.append("No currency holder found!");
        }

        // Amount to Refill Hover Box
        ScreenRect rectHoverRefill = new ScreenRect(getScreenX() + 8, getScreenY() + 17, 70, 16);
        if (rectHoverRefill.contains(mouseX, mouseY)) {
            List<Component> tooltip = List.of(Component.literal("").append(currentCurrency), Component.literal("Cost to Refill Time: ").append(CurrencyHelper.formatCurrency(rentAcceptor.getCostToRefillRentTime(), true)));
            guiGraphics.renderTooltip(font, tooltip, Optional.empty(), mouseX, mouseY);
        }


        // Time Left Hover Box
        ScreenRect rectHoverTimeLeft = new ScreenRect(getScreenX() + 8, getScreenY() + 40, 160, 7);
        if (rectHoverTimeLeft.contains(mouseX, mouseY)) {
            List<Component> tooltip = List.of(Component.literal("Remaining: ").append(rentAcceptor.getFormattedTime(rentAcceptor.getRemainingRentSeconds())), Component.literal("Max: ").append(rentAcceptor.getFormattedTime(Math.round(rentAcceptor.getMaxRentSeconds()))));
            guiGraphics.renderTooltip(font, tooltip, Optional.empty(), mouseX, mouseY);
        }
    }

    public void setWarningMessage(String message) {
        this.warningMessage = message;
        this.warningMessageTimeout = System.currentTimeMillis() + 3000;
    }
}