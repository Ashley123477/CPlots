package com.ashley.cplots.file;

import com.ashley.cplots.api.util.helper.FileHelper;
import com.google.gson.reflect.TypeToken;

public class DirtyFile {

    public static long dirtyDate;

    public static void init() {
        dirtyDate = FileHelper.readFileOrCreate("Dirty", (long)0, new TypeToken<Long>(){});
    }

    public static void markDirty() {
        FileHelper.saveToFile("Dirty", System.nanoTime());
        dirtyDate = System.nanoTime();
    }
}
