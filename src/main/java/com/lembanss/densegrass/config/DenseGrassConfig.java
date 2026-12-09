package com.lembanss.densegrass.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;

public class DenseGrassConfig {
    private static final File CONFIG_FILE = new File(FabricLoader.getInstance().getConfigDir().toFile(), "densegrass_lembanss.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static DenseGrassConfig INSTANCE = new DenseGrassConfig();

    public enum GrassStyle {
        RIBBON_FUR("Ribbon Fur (Ultra Lush)"),
        SILKY_BLADES("Silky Blades"),
        WILD_MEADOW("Wild Meadow (V-Twin)");

        private final String displayName;
        GrassStyle(String displayName) { this.displayName = displayName; }
        @Override public String toString() { return displayName; }
    }

    public enum WindStyle {
        CURVED_WAVEFRONT("Curved Wavefront (S-Wave)"),
        DIRECTIONAL_GUSTS("Directional Gusts (Leaning)"),
        GENTLE_BREEZE("Gentle Breeze (Classic)");

        private final String displayName;
        WindStyle(String displayName) { this.displayName = displayName; }
        @Override public String toString() { return displayName; }
    }

    // General & Shape
    public boolean enabled = true;
    public GrassStyle grassStyle = GrassStyle.RIBBON_FUR;
    public int renderChunks = 3;
    public int grassDensity = 24;
    public float grassHeight = 1.35f;
    public float heightVariation = 0.48f;
    public float grassThickness = 1.4f;
    public float spreadAngle = 0.22f;
    public boolean growOnDirt = false;
    public boolean hideVanillaGrass = true;

    // Wind & Physics
    public WindStyle windStyle = WindStyle.CURVED_WAVEFRONT;
    public int windChunks = 2;
    public float windSpeed = 1.2f;
    public float windStrength = 1.0f;
    public int windDirection = 30;
    public float waveScale = 1.0f;
    public boolean entityPhysics = true;
    public float pushForce = 0.72f;

    // Colors & Visuals
    public float grassBrightness = 0.82f;
    public float rootShadow = 0.65f;
    public float goldenTipTint = 0.0f;

    public static void load() {
        if (CONFIG_FILE.exists()) {
            try (FileReader reader = new FileReader(CONFIG_FILE)) {
                DenseGrassConfig loaded = GSON.fromJson(reader, DenseGrassConfig.class);
                if (loaded != null) {
                    if (loaded.grassStyle == null) loaded.grassStyle = GrassStyle.RIBBON_FUR;
                    if (loaded.windStyle == null) loaded.windStyle = WindStyle.CURVED_WAVEFRONT;
                    INSTANCE = loaded;
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        } else {
            save();
        }
    }

    public static void save() {
        try (FileWriter writer = new FileWriter(CONFIG_FILE)) {
            GSON.toJson(INSTANCE, writer);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
