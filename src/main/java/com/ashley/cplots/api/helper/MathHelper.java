package com.ashley.cplots.api.helper;

public final class MathHelper {

    private MathHelper() {
    }

    public static int scaleInt(int value, int maxValue, int desiredMaxScale) {
        return maxValue <= 0 ? 0 : (int) (value * (double) desiredMaxScale / maxValue);
    }
}
