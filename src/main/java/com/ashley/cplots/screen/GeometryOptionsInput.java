package com.ashley.cplots.screen;

import com.ashley.cplots.packet.PacketAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** One complete geometry submission, validated before any packet or local toggle is changed. */
public final class GeometryOptionsInput {
    private GeometryOptionsInput() {}
    public enum Field {
        OFFSET_X("Offset X"), OFFSET_Y("Offset Y"), OFFSET_Z("Offset Z"),
        SIZE_X("Size X"), SIZE_Y("Size Y"), SIZE_Z("Size Z"), PRIORITY("Priority");
        final String label;
        Field(String label) { this.label = label; }
    }
    public record Values(BlockPos offset, BlockPos size, int priority) {}
    public static final class Invalid extends IllegalArgumentException {
        private final Field field;
        Invalid(Field field, String message) { super(message); this.field = field; }
        public Field field() { return field; }
    }
    public static Values parse(Level level, BlockPos origin, String[] geometry, String priority, boolean mine) {
        if (geometry.length != 6) throw new IllegalArgumentException("Expected six geometry fields");
        int[] values = new int[6];
        for (int i = 0; i < values.length; i++) {
            Field field = Field.values()[i];
            values[i] = integer(geometry[i], field);
            if (i >= 3 && (values[i] < 1 || values[i] > 256))
                throw new Invalid(field, field.label + " must be a whole number from 1 to 256.");
        }
        int parsedPriority = priority == null ? 0 : integer(priority, Field.PRIORITY);
        if (parsedPriority < -1_000_000 || parsedPriority > 1_000_000)
            throw new Invalid(Field.PRIORITY, "Priority must be from -1000000 to 1000000.");
        BlockPos offset = new BlockPos(values[0], values[1], values[2]);
        BlockPos size = new BlockPos(values[3], values[4], values[5]);
        String reason = PacketAccess.geometryError(level, origin, offset, size);
        if (reason != null) {
            long x = (long) origin.getX() + offset.getX(), z = (long) origin.getZ() + offset.getZ();
            Field field = x < -30_000_000 || x + size.getX() > 30_000_000 ? Field.OFFSET_X
                    : z < -30_000_000 || z + size.getZ() > 30_000_000 ? Field.OFFSET_Z : Field.OFFSET_Y;
            throw new Invalid(field, "Invalid region: " + reason + ".");
        }
        if (mine && !PacketAccess.validOperationRegion(size))
            throw new Invalid(Field.SIZE_X, "Mine volume must be at most 1000000 blocks.");
        return new Values(offset, size, parsedPriority);
    }
    private static int integer(String text, Field field) {
        try { return Integer.parseInt(text == null ? "" : text.trim()); }
        catch (NumberFormatException invalid) {
            throw new Invalid(field, field.label + " must be a whole number within the integer range.");
        }
    }
}
