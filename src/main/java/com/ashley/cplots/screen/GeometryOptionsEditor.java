package com.ashley.cplots.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import java.util.EnumMap;
import java.util.function.Consumer;
import static com.ashley.cplots.screen.GeometryOptionsInput.Field;

/** Keeps pending editor text and validation feedback across native screen reinitialization. */
@OnlyIn(Dist.CLIENT)
public final class GeometryOptionsEditor {
    private final EnumMap<Field, EditBox> fields = new EnumMap<>(Field.class);
    private final EnumMap<Field, Integer> authoritative = new EnumMap<>(Field.class);
    private String message = "";
    private Field invalidField;
    public EditBox register(Field field, EditBox box, int initial) {
        EditBox previous = fields.put(field, box);
        box.setMaxLength(15);
        box.setValue(previous == null ? Integer.toString(initial) : previous.getValue());
        authoritative.putIfAbsent(field, initial);
        box.setResponder(value -> clearError());
        if (field == invalidField) box.setTextColor(0xFF5555);
        return box;
    }
    public String[] geometry() {
        String[] values = new String[6];
        for (int i = 0; i < values.length; i++) values[i] = fields.get(Field.values()[i]).getValue();
        return values;
    }
    public void clearError() {
        message = ""; invalidField = null;
        fields.values().forEach(box -> box.setTextColor(0xE0E0E0));
    }
    public String message() { return message; }
    public void showError(GeometryOptionsInput.Invalid error, Consumer<EditBox> focus) {
        clearError(); message = error.getMessage(); invalidField = error.field(); restoreFocus(focus);
    }
    public void restoreFocus(Consumer<EditBox> focus) {
        if (invalidField != null) {
            EditBox box = fields.get(invalidField);
            box.setTextColor(0xFF5555); focus.accept(box); box.setFocused(true);
        }
    }
    /** Accept server updates only when they cannot overwrite a pending edit. */
    public void refresh(Field field, int value) {
        Integer previous = authoritative.put(field, value);
        EditBox box = fields.get(field);
        if (previous != null && previous != value && box.getValue().equals(Integer.toString(previous))) {
            // Do not clear unrelated validation feedback for an authoritative update.
            box.setResponder(null); box.setValue(Integer.toString(value)); box.setResponder(text -> clearError());
        }
    }
    public void normalize(GeometryOptionsInput.Values values) {
        int[] numbers = {values.offset().getX(), values.offset().getY(), values.offset().getZ(),
                values.size().getX(), values.size().getY(), values.size().getZ(), values.priority()};
        fields.forEach((field, box) -> box.setValue(Integer.toString(numbers[field.ordinal()])));
    }
    public void renderError(GuiGraphics graphics, Font font, int width, int y) {
        if (message.isEmpty()) return;
        for (var line : font.split(Component.literal(message), Math.max(80, Math.min(360, width - 16)))) {
            graphics.drawString(font, line, (width - font.width(line)) / 2, y, 0xFF5555);
            y += font.lineHeight + 2;
        }
    }
}
