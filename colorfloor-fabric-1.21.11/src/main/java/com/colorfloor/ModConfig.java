package com.colorfloor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("colorfloor.json");

    public static boolean enabled = true;
    public static int roundSeconds = 60;
    public static int restoreSeconds = 10;
    public static int radius = 24;
    public static boolean onlyNearbyColors = true;

    private static class ConfigData {
        boolean enabled = true;
        int roundSeconds = 60;
        int restoreSeconds = 10;
        int radius = 24;
        boolean onlyNearbyColors = true;
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static void load() {
        if (!Files.exists(CONFIG_PATH)) {
            save();
            return;
        }
        try {
            String json = Files.readString(CONFIG_PATH);
            ConfigData data = GSON.fromJson(json, ConfigData.class);
            if (data != null) {
                enabled = data.enabled;
                roundSeconds = clamp(data.roundSeconds, 10, 300);
                restoreSeconds = clamp(data.restoreSeconds, 3, 60);
                radius = clamp(data.radius, 8, 48);
                onlyNearbyColors = data.onlyNearbyColors;
            }
        } catch (IOException ignored) {
        }
    }

    public static void save() {
        ConfigData data = new ConfigData();
        data.enabled = enabled;
        data.roundSeconds = roundSeconds;
        data.restoreSeconds = restoreSeconds;
        data.radius = radius;
        data.onlyNearbyColors = onlyNearbyColors;
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(data));
        } catch (IOException ignored) {
        }
    }
}
