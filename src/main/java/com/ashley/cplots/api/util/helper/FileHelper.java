package com.ashley.cplots.api.util.helper;

import com.ashley.cplots.main.CPlotsRef;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Type;

public class FileHelper {

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .serializeNulls()
            .disableHtmlEscaping()
            .create();

    /**
     * Reads a JSON file or creates one with default data if the file doesn't exist.
     *
     * @param fileName         The name of the file (without the extension).
     * @param defaultData      The default data to write if the file doesn't exist.
     * @param token            The type token for deserialization.
     * @param <T>              The type of data to read/write.
     * @return The data read from the file, or the default data if the file was created.
     */
    public static <T> T readFileOrCreate(String fileName, T defaultData, TypeToken<T> token) {
        File jsonFile = getFile(fileName);

        try {
            if (!jsonFile.exists()) {
                System.out.println("[DEBUG] File does not exist. Creating new file: " + jsonFile.getAbsolutePath());
                if (jsonFile.createNewFile()) {
                    writeToFile(jsonFile, defaultData, token.getType());
                    System.out.println("[DEBUG] Created new file with default data.");
                }
                return defaultData;
            }

            System.out.println("[DEBUG] Reading existing file: " + jsonFile.getAbsolutePath());
            T data = GSON.fromJson(new FileReader(jsonFile), token.getType());
            System.out.println("[DEBUG] Data read from file: " + data);
            return data;

        } catch (IOException e) {
            System.out.println("[DEBUG] Error reading or creating file: " + e.getMessage());
            e.printStackTrace();
        }

        return null;
    }

    /**
     * Saves data to a JSON file.
     *
     * @param fileName The name of the file (without the extension).
     * @param data     The data to save.
     * @param <T>      The type of data to save.
     */
    public static <T> void saveToFile(String fileName, T data) {
        File jsonFile = getFile(fileName);

        try {
            writeToFile(jsonFile, data, new TypeToken<T>() {}.getType());
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * Gets a file object for the given file name within the config directory.
     *
     * @param fileName The name of the file (without the extension).
     * @return The File object.
     */
    private static File getFile(String fileName) {
        File directory = new File(CPlotsRef.CONFIG_DIR);

        // Ensure the directory exists.
        if (!directory.exists()) {
            directory.mkdirs();
        }

        return new File(directory, fileName + ".json");
    }

    /**
     * Writes data to a file in JSON format.
     *
     * @param file The file to write to.
     * @param data The data to write.
     * @param type The type of the data.
     * @param <T>  The type of the data.
     * @throws IOException If an error occurs during file writing.
     */
    private static <T> void writeToFile(File file, T data, Type type) throws IOException {
        try (FileWriter writer = new FileWriter(file)) {
            String json = GSON.toJson(data, type);
            writer.write(json);
        }
    }
}
