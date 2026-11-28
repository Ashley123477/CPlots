package com.ashley.cplots.screen;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.cplots.api.util.RentAcceptorWrapper;
import com.ashley.cplots.api.util.helper.RentBankBalance;
import com.ashley.cplots.api.util.ScreenContainerBase;
import com.ashley.cplots.api.util.SmoothButton;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.packet.CalculateRentAcceptorCountPacket;
import com.ashley.cplots.packet.CalculateRentAcceptorLimitPacket;
import com.ashley.cplots.packet.RentAcceptorPacket;
import com.ashley.cplots.registry.PacketRegistry;
import com.ashley.cplots.screen.menu.RentAcceptorMenu;
import com.ashley.cplots.api.helper.MathHelper;

import com.ashley.cplots.api.screen.ScreenRect;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.List;
import java.util.Optional;

@OnlyIn(Dist.CLIENT)
public class RentAcceptorScreen extends ScreenContainerBase<RentAcceptorMenu> {

    ResourceLocation TooltipTexture = ResourceLocation.fromNamespaceAndPath("cplots", "textures/gui/tooltip.png");

    private final RentAcceptorBlockEntity rentAcceptor;

    private SmoothButton loadPlotBtn;
    private SmoothButton payRentBtn;
    private SmoothButton stopRentBtn;
    private RentStatusText statusText;
    private RentStatusLayout statusLayout;
    private final RentBankBalance bankBalance = new RentBankBalance();

    public int typeCount = -1;
    public int typeLimit = -1;

    public String teamName = "";
    private String warningMessage = "";
    private long warningMessageTimeout = 0;

    public RentAcceptorScreen(RentAcceptorMenu menu, Inventory playerInv, Component useless) {
        super(menu, playerInv, menu.getBlockEntity().getDisplayName());
        textureLocation = ResourceLocation.fromNamespaceAndPath(CPlotsRef.MOD_ID, "textures/gui/rent_acceptor.png");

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
        updateStatusLayout();

        payRentBtn=addRenderableWidget(new SmoothButton(getScreenX() + 8, getScreenY() + 17, 70, Component.translatable("screen.rent_acceptor.btn.payrent"), (btn) -> payRent()));
        stopRentBtn=addRenderableWidget(new SmoothButton(getScreenX() + 98, getScreenY() + 17, 70, Component.translatable("screen.rent_acceptor.btn.stoprent"), (btn) -> stopRent()));

        loadPlotBtn = addRenderableWidget(new SmoothButton(getScreenX() + (getXSize() / 2) - 35, statusLayout.loadButtonY(), 70, Component.translatable("screen.rent_acceptor.btn.loadplot"), (btn) -> loadPlot()));
        updateStatusLayout();

        calculateCount();
        calculateLimit();
        refreshBankBalance();
    }

    @Override public int getScreenX() { return leftPos; }
    @Override public int getScreenY() { return topPos; }

    private void updateStatusLayout() {
        boolean countdown=rentAcceptor.autoPlotReset && rentAcceptor.getTimeUntilPlotReset()>0
                && rentAcceptor.getTimeUntilPlotReset()<rentAcceptor.plotResetTimeSeconds;
        boolean loadButton=countdown && com.ashley.cplots.packet.PacketAccess.isAdministrator(Minecraft.getInstance().player);
        if(System.currentTimeMillis()>=warningMessageTimeout) warningMessage="";
        statusText=new RentStatusText(font,RentStatusLayout.textWidth(width),
                countdown ? "Plot will reset in: "+rentAcceptor.getFormattedTime(rentAcceptor.getTimeUntilPlotReset()) : "",
                rentAcceptor.rentType+": "+typeCount+" / "+typeLimit,warningMessage);
        statusLayout=RentStatusLayout.calculate(width,height,imageWidth,imageHeight,font.lineHeight,statusText.lines().size(),
                !rentAcceptor.residentTeamName.isEmpty(),loadButton);
        leftPos=statusLayout.panelX(); topPos=statusLayout.panelY();
        if(payRentBtn!=null) payRentBtn.setPosition(leftPos+8,topPos+17);
        if(stopRentBtn!=null) stopRentBtn.setPosition(leftPos+98,topPos+17);
        if(loadPlotBtn!=null) {
            loadPlotBtn.setPosition(leftPos+imageWidth/2-35,statusLayout.loadButtonY());
            loadPlotBtn.visible=loadButton;
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshBankBalance();

        if (Minecraft.getInstance().level.getGameTime() % 20 == 0) {
            calculateCount();
            calculateLimit();
        }
    }

    private void refreshBankBalance() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        boolean wallet = CurrencyHelper.getCurrentWallet(mc.player).getItem() instanceof WalletItem;
        bankBalance.refresh(mc.level.getGameTime(), wallet, () -> {
            var bank = rentAcceptor.getBank();
            return bank == null || bank.getCurrencyInventory() == null ? -1 : bank.getCurrencyInventory().getCurrency();
        });
    }

    private void payRent() {

        if (typeCount == -1 || typeLimit == -1) {
            return;
        }

        PacketRegistry.CHANNEL.sendToServer(new RentAcceptorPacket("payRent", rentAcceptor.getBlockPos(), 0, 0, "", "", 0));
    }

    private void stopRent () {


        PacketRegistry.CHANNEL.sendToServer(new RentAcceptorPacket("stoprent", rentAcceptor.getBlockPos()));
    }

    private void loadPlot() {
        PacketRegistry.CHANNEL.sendToServer(new RentAcceptorPacket("loadplot", rentAcceptor.getBlockPos()));
    }

    private void calculateCount()  {
        if (!validRentType()) return;
        PacketRegistry.CHANNEL.sendToServer(new CalculateRentAcceptorCountPacket(rentAcceptor.rentType));
    }

    private void calculateLimit()  {
        if (validRentType()) {
        PacketRegistry.CHANNEL.sendToServer(new CalculateRentAcceptorLimitPacket(rentAcceptor.rentType));
        }
    }

    private boolean validRentType() {
        if (com.ashley.cplots.api.util.helper.RentType.valid(rentAcceptor.rentType)) return true;
        typeCount = typeLimit = -1;
        setWarningMessage("This plot has an invalid rent type; contact an operator.");
        return false;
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
                MathHelper.scaleInt(Math.min(rentAcceptor.getRemainingRentSeconds(),rentAcceptor.getMaxRentDurationSeconds()), rentAcceptor.getMaxRentDurationSeconds(), 161),
                7
        );

        guiGraphics.blit(textureLocation, rectTimeLeft.x, rectTimeLeft.y, 0, 136, rectTimeLeft.width, rectTimeLeft.height);

        guiGraphics.pose().popPose(); // Using pose stack from GuiGraphics
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        updateStatusLayout();
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        statusText.render(guiGraphics,font,width,statusLayout);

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

            guiGraphics.blit(textureLocation, rectTimeLeft.x, rectTimeLeft.y, rectTimeLeft.width, rectTimeLeft.height, 0, 143, 160, 11, 256, 256);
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
        long currencyAmount = walletStack.getOrDefault(com.ashley.ceconomy.registry.DataComponentRegistry.WALLET_CURRENCY.get(), 0L);

        if (!walletStack.isEmpty() && walletStack.getItem() instanceof WalletItem wallet) {
            currentCurrency.append("Wallet: ").append(CurrencyHelper.formatCurrency(currencyAmount, true));

        } else if (bankBalance.balance() >= 0) {
            currentCurrency.append("Bank: ").append(CurrencyHelper.formatCurrency(bankBalance.balance(), true));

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
            List<Component> tooltip = List.of(Component.literal("Remaining: ").append(rentAcceptor.getFormattedTime(rentAcceptor.getRemainingRentSeconds())), Component.literal("Max: ").append(rentAcceptor.getFormattedTime(rentAcceptor.getMaxRentDurationSeconds())));
            guiGraphics.renderTooltip(font, tooltip, Optional.empty(), mouseX, mouseY);
        }
    }

    public void setWarningMessage(String message) {
        this.warningMessage = message;
        this.warningMessageTimeout = System.currentTimeMillis() + 3000;
    }
}
