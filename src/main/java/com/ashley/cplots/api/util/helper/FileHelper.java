package com.ashley.cplots.api.util.helper;
import com.ashley.cplots.main.CPlotsRef;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
public final class FileHelper {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static Path worldDirectory;
    public static void configure(MinecraftServer server) {
        worldDirectory = server.getWorldPath(LevelResource.ROOT).resolve("data/cplots");
    }
    private static Path getFile(String name) {
        boolean worldData = name.equals("RegionTeams") || name.equals("PlayerData") || name.equals("PlotLedger");
        if (worldData && worldDirectory == null) throw new IllegalStateException("CPlots world data accessed before server startup");
        return (worldData ? worldDirectory : Path.of(CPlotsRef.CONFIG_DIR)).resolve(name + ".json");
    }
    public static <T> T readFileOrCreate(String name, T defaults, TypeToken<T> token) {
        Path file = getFile(name);
        if (!Files.exists(file)) { saveToFile(name, defaults); return defaults; }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            T value = GSON.fromJson(reader, token.getType());
            if (value == null) throw new IllegalStateException("Empty CPlots data file: " + file);
            return value;
        } catch (IOException | com.google.gson.JsonParseException error) {
            throw new IllegalStateException("Cannot read CPlots data; file preserved: " + file, error);
        }
    }
    public static <T> void saveToFile(String name, T data) {
        Path file = getFile(name);
        try {
            AtomicJsonFile.write(file, writer -> GSON.toJson(data, writer));
        } catch (IOException error) { throw new IllegalStateException("Cannot save CPlots data: " + file, error); }
    }
}
