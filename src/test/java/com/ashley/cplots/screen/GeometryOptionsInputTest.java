package com.ashley.cplots.screen;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static com.ashley.cplots.screen.GeometryOptionsInput.Field.*;
import static org.junit.jupiter.api.Assertions.*;

class GeometryOptionsInputTest {
    private static String[] valid() { return new String[]{"0", "1", "0", "16", "16", "16"}; }
    @Test void malformedAndOverflowingInputsNeverBecomeZero() {
        for (int i = 0; i < 6; i++) for (String invalid : new String[]{"", "bad", "1.5", "2147483648", "-2147483649"}) {
            String[] text = valid(); text[i] = invalid;
            int index = i;
            var error = assertThrows(GeometryOptionsInput.Invalid.class,
                    () -> GeometryOptionsInput.parse(null, BlockPos.ZERO, text, "0", false));
            assertEquals(GeometryOptionsInput.Field.values()[index], error.field());
            assertEquals(invalid, text[i]);
        }
        for (String invalid : new String[]{"", "bad", "1.5", "2147483648"})
            assertEquals(PRIORITY, assertThrows(GeometryOptionsInput.Invalid.class,
                    () -> GeometryOptionsInput.parse(null, BlockPos.ZERO, valid(), invalid, false)).field());
    }
    @Test void sizeAxesArePositiveAndBoundedBeforeAnySubmission() {
        for (int i = 3; i < 6; i++) for (String invalid : new String[]{"0", "-1", "257"}) {
            String[] text = valid(); text[i] = invalid;
            assertThrows(GeometryOptionsInput.Invalid.class,
                    () -> GeometryOptionsInput.parse(null, BlockPos.ZERO, text, "12", false));
        }
    }
    @Test void priorityUsesServerBounds() {
        for (String invalid : new String[]{"-1000001", "1000001"})
            assertThrows(GeometryOptionsInput.Invalid.class,
                    () -> GeometryOptionsInput.parse(null, BlockPos.ZERO, valid(), invalid, false));
        assertEquals(-1_000_000, GeometryOptionsInput.parse(null, BlockPos.ZERO, valid(), "-1000000", false).priority());
        assertEquals(1_000_000, GeometryOptionsInput.parse(null, BlockPos.ZERO, valid(), "1000000", false).priority());
    }
    @Test void explicitZeroAndNegativeOffsetsRemainValid() {
        var values = GeometryOptionsInput.parse(null, BlockPos.ZERO, new String[]{" -12 ", "0", "3", "1", "2", "3"}, " 0 ", true);
        assertEquals(new BlockPos(-12, 0, 3), values.offset());
        assertEquals(new BlockPos(1, 2, 3), values.size()); assertEquals(0, values.priority());
    }
    @Test void worldBoundsAndCoordinateOverflowAreRejected() {
        for (int axis = 0; axis < 3; axis++) {
            String[] text = valid(); text[axis] = Integer.toString(Integer.MAX_VALUE);
            assertThrows(GeometryOptionsInput.Invalid.class,
                    () -> GeometryOptionsInput.parse(null, new BlockPos(10, 10, 10), text, "0", false));
        }
        assertThrows(GeometryOptionsInput.Invalid.class, () -> GeometryOptionsInput.parse(null,
                new BlockPos(29_999_999, 0, 0), valid(), "0", false));
    }
    @Test void mineVolumeLimitDoesNotRestrictProtectorGeometry() {
        String[] text = {"0", "0", "0", "100", "100", "100"};
        assertDoesNotThrow(() -> GeometryOptionsInput.parse(null, BlockPos.ZERO, text, null, true));
        text[3] = "101";
        assertThrows(GeometryOptionsInput.Invalid.class, () -> GeometryOptionsInput.parse(null, BlockPos.ZERO, text, null, true));
        assertDoesNotThrow(() -> GeometryOptionsInput.parse(null, BlockPos.ZERO, text, "0", false));
    }
}
