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
        PRISMATIC_3D("Prismatic 3D (Folded Spine)"),
        RIBBON_FUR("Ribbon Fur (Ultra Lush)"),
        SILKY_BLADES("Silky Blades"),
        WILD_MEADOW("Wild Meadow (V-Twin)");

        private final String displayName;
        GrassStyle(String displayName) { this.displayName = displayName; }
        @Override public String toString() { return displayName; }
    }


    public enum WindStyle {
        CLUMP_SWIRL("Clump Swirl (Organic Meadow)"),
        CURVED_WAVEFRONT("Curved Wavefront (S-Wave)"),
        DIRECTIONAL_GUSTS("Directional Gusts (Leaning)"),
        GENTLE_BREEZE("Gentle Breeze (Elliptical Carpet)");

        private final String displayName;
        WindStyle(String displayName) { this.displayName = displayName; }
        @Override public String toString() { return displayName; }
    }

    // Tab 1: General & Shape (Slider-Friendly Percent Values)
    public boolean enabled = true;
    public GrassStyle grassStyle = GrassStyle.RIBBON_FUR;
    public int renderChunks = 3;
    public int grassDensity = 32;
    public int grassHeightPct = 135;       // 50% to 300%
    public int heightVariationPct = 55;    // 0% to 100%
    public int grassPatchinessPct = 25;    // 0% to 100%
    public int grassThicknessPct = 135;    // 50% to 250%
    public int spreadAnglePct = 30;        // 0% to 100%
    public boolean growOnDirt = false;
    public boolean hideVanillaGrass = true;

    // Tab 2: Wind, Physics & Particles
    public WindStyle windStyle = WindStyle.CLUMP_SWIRL;
    public int windChunks = 2;
    public int windStrengthPct = 115;      // 0% to 250%
    public int windDirection = 30;         // 0 to 360 deg
    public int windSpeedPct = 120;         // 10% to 300%
    public int waveScalePct = 90;          // 25% to 250%
    public boolean entityPhysics = true;
    public int pushForcePct = 80;          // 10% to 200%
    public int trailRecoveryPct = 40;      // 5% to 150% (0.5s to 15s)
    public boolean enableParticles = true;
    public int particleBurstCount = 12;    // 1 to 40 particles per impact

    // Tab 3: Colors & Gloss Sheen
    public int grassBrightnessPct = 88;    // 40% to 140%
    public int rootShadowPct = 58;         // 20% to 100%
    public boolean customTipColorEnabled = true;
    public int customTipColor = 0x8CE052;  // Hex RGB for grass tips
    public int tipColorBlendPct = 35;      // 0% to 100%
    public int colorVariationPct = 22;     // 0% to 60%
    public int sheenIntensityPct = 45;     // 0% to 150% (Sunlit Gloss)
    public boolean snowyFrostTips = true;

    public static void load() {
        if (CONFIG_FILE.exists()) {
            try (FileReader reader = new FileReader(CONFIG_FILE)) {
                DenseGrassConfig loaded = GSON.fromJson(reader, DenseGrassConfig.class);
                if (loaded != null) {
                    if (loaded.grassStyle == null) loaded.grassStyle = GrassStyle.PRISMATIC_3D;
                    if (loaded.windStyle == null) loaded.windStyle = WindStyle.CLUMP_SWIRL;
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
