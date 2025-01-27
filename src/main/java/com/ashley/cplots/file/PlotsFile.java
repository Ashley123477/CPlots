package com.ashley.cplots.file;

import com.ashley.cplots.api.util.helper.FileHelper;
import com.google.gson.reflect.TypeToken;

import java.util.HashMap;
import java.util.Map;

public class PlotsFile {

    public static Map<String, PlotEntry> list;

    public static void init() {
        System.out.println("[DEBUG] Initialising PlotsFile...");
        list = FileHelper.readFileOrCreate("Plots", getDefaultPlots(), new TypeToken<Map<String, PlotEntry>>() {});
        System.out.println("[DEBUG] PlotsFile list: " + list);
    }

    /**
     * Provides the default plot entries.
     *
     *
     * @return A map of default plot entries.
     */
    private static Map<String, PlotEntry> getDefaultPlots() {
        Map<String, PlotEntry> entries = new HashMap<>();
        entries.put("bilbo_motel_room", new PlotEntry("Residential", 8, 100, true, 10));
        entries.put("bilbo_motel_room_max", new PlotEntry("Residential", 24, 1000, true, 10));
        return entries;
    }

    /**
     * Represents an entry in the plots file.
     */
    public static final class PlotEntry {

        private final String rentType;
        private final float rentTimeHours;
        private final long rentCost;
        private final boolean autoReset;
        private final long resetTimeSeconds;

        public PlotEntry(String rentType, int rentTimeHours, long rentCost, boolean autoReset, long resetTimeSeconds) {
            this.rentType = rentType;
            this.rentTimeHours = rentTimeHours;
            this.rentCost = rentCost;
            this.autoReset = autoReset;
            this.resetTimeSeconds = resetTimeSeconds;
        }

        public String getRentType() {
            return rentType;
        }

        public float getRentTimeHours() {
            return rentTimeHours;
        }

        public long getRentCost() {
            return rentCost;
        }

        public boolean isAutoReset() {
            return autoReset;
        }

        public long getResetTimeSeconds() {
            return resetTimeSeconds;
        }

        @Override
        public String toString() {
            return "PlotEntry{" +
                    "rentType='" + rentType + '\'' +
                    ", rentTimeHours=" + rentTimeHours +
                    ", rentCost=" + rentCost +
                    ", autoReset=" + autoReset +
                    ", resetTimeSeconds=" + resetTimeSeconds +
                    '}';
        }
    }
}
