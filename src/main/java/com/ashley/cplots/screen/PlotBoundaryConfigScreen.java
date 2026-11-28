package com.ashley.cplots.screen;

import com.ashley.cplots.config.CPlotsConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Client preferences apply immediately; closing (Done or Escape) saves the client TOML. */
public final class PlotBoundaryConfigScreen extends Screen {
    private final Screen parent;
    public PlotBoundaryConfigScreen(Screen parent) {
        super(Component.literal("CPlots Config")); this.parent = parent;
    }
    private static Component toggleLabel() {
        return Component.literal("Show plot boundaries with F3+B: "
                + (CPlotsConfig.CLIENT.showPlotBoundaries.get() ? "ON" : "OFF"));
    }
    @Override protected void init() {
        int w = Math.min(310, width - 20), x = (width - w) / 2;
        int y = Math.max(35, height / 2 - 45);
        addRenderableWidget(Button.builder(toggleLabel(), button -> {
            CPlotsConfig.CLIENT.showPlotBoundaries.set(!CPlotsConfig.CLIENT.showPlotBoundaries.get());
            button.setMessage(toggleLabel());
        }).bounds(x, y, w, 20).build());
        var distance = new DistanceSlider(x, y + 26, w);
        distance.setTooltip(Tooltip.create(Component.literal(
                "0 matches render distance. Lower values limit distance to the region bounds. Only client-loaded region data is available.")));
        addRenderableWidget(distance);
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
                .bounds((width - 150) / 2, y + 68, 150, 20).build());
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 16, 0xFFFFFF);
    }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public void removed() { CPlotsConfig.CLIENT_SPEC.save(); }
    private static final class DistanceSlider extends AbstractSliderButton {
        DistanceSlider(int x, int y, int width) {
            super(x, y, width, 20, Component.empty(), CPlotsConfig.CLIENT.boundaryDistance.get() / 32.0);
            updateMessage();
        }
        private int chunks() { return (int) Math.round(value * 32); }
        @Override protected void updateMessage() {
            setMessage(Component.literal("Boundary distance: " + (chunks() == 0 ? "Match render distance" : chunks() + " chunks")));
        }
        @Override protected void applyValue() { CPlotsConfig.CLIENT.boundaryDistance.set(chunks()); }
    }
}
