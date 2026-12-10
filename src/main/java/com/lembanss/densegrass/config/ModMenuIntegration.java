package com.lembanss.densegrass.config;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.text.Text;

public class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> {
            ConfigBuilder builder = ConfigBuilder.create()
                    .setParentScreen(parent)
                    .setTitle(Text.literal("Dense Grass for LembanSs v1.3"));

            ConfigEntryBuilder eb = builder.entryBuilder();

            // Tab 1: General & Shape
            ConfigCategory shapeCat = builder.getOrCreateCategory(Text.literal("General & Shape"));

            shapeCat.addEntry(eb.startBooleanToggle(Text.literal("Enable Dense Grass"), DenseGrassConfig.INSTANCE.enabled)
                    .setDefaultValue(true)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.enabled = val)
                    .build());

            shapeCat.addEntry(eb.startEnumSelector(Text.literal("Grass Shape Style"), DenseGrassConfig.GrassStyle.class, DenseGrassConfig.INSTANCE.grassStyle)
                    .setDefaultValue(DenseGrassConfig.GrassStyle.RIBBON_FUR)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassStyle = val)
                    .build());

            shapeCat.addEntry(eb.startIntSlider(Text.literal("Grass Render Distance (Chunks)"), DenseGrassConfig.INSTANCE.renderChunks, 1, 32)
                    .setDefaultValue(3)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.renderChunks = val)
                    .build());

            shapeCat.addEntry(eb.startIntSlider(Text.literal("Grass Density (Blades/Block)"), DenseGrassConfig.INSTANCE.grassDensity, 1, 100)
                    .setDefaultValue(28)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassDensity = val)
                    .build());

            shapeCat.addEntry(eb.startFloatField(Text.literal("Grass Height Multiplier"), DenseGrassConfig.INSTANCE.grassHeight)
                    .setDefaultValue(1.35f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassHeight = val)
                    .build());

            shapeCat.addEntry(eb.startFloatField(Text.literal("Height Variation (0.0 Flat - 1.0 Wild)"), DenseGrassConfig.INSTANCE.heightVariation)
                    .setDefaultValue(0.55f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.heightVariation = val)
                    .build());

            shapeCat.addEntry(eb.startFloatField(Text.literal("Natural Patchiness (0.0 Even - 1.0 Clumpy)"), DenseGrassConfig.INSTANCE.grassPatchiness)
                    .setDefaultValue(0.25f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassPatchiness = val)
                    .build());

            shapeCat.addEntry(eb.startFloatField(Text.literal("Grass Thickness Multiplier"), DenseGrassConfig.INSTANCE.grassThickness)
                    .setDefaultValue(1.35f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassThickness = val)
                    .build());

            shapeCat.addEntry(eb.startFloatField(Text.literal("Blade Outward Spread (0.0 Straight - 0.6 Wide)"), DenseGrassConfig.INSTANCE.spreadAngle)
                    .setDefaultValue(0.28f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.spreadAngle = val)
                    .build());

            shapeCat.addEntry(eb.startBooleanToggle(Text.literal("Grow on Dirt & Coarse Dirt"), DenseGrassConfig.INSTANCE.growOnDirt)
                    .setDefaultValue(false)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.growOnDirt = val)
                    .build());

            shapeCat.addEntry(eb.startBooleanToggle(Text.literal("Hide Vanilla Grass Plants"), DenseGrassConfig.INSTANCE.hideVanillaGrass)
                    .setDefaultValue(true)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.hideVanillaGrass = val)
                    .build());

            // Tab 2: Wind & Physics
            ConfigCategory windCat = builder.getOrCreateCategory(Text.literal("Wind & Physics"));

            windCat.addEntry(eb.startEnumSelector(Text.literal("Wind Motion Style"), DenseGrassConfig.WindStyle.class, DenseGrassConfig.INSTANCE.windStyle)
                    .setDefaultValue(DenseGrassConfig.WindStyle.CURVED_WAVEFRONT)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.windStyle = val)
                    .build());

            windCat.addEntry(eb.startIntSlider(Text.literal("Wind Animation Distance (Chunks)"), DenseGrassConfig.INSTANCE.windChunks, 0, 32)
                    .setDefaultValue(2)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.windChunks = val)
                    .build());

            windCat.addEntry(eb.startFloatField(Text.literal("Wind Lean Strength (0.2 Gentle - 2.0 Storm)"), DenseGrassConfig.INSTANCE.windStrength)
                    .setDefaultValue(1.15f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.windStrength = val)
                    .build());

            windCat.addEntry(eb.startIntSlider(Text.literal("Wind Direction Angle (Degrees)"), DenseGrassConfig.INSTANCE.windDirection, 0, 360)
                    .setDefaultValue(30)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.windDirection = val)
                    .build());

            windCat.addEntry(eb.startFloatField(Text.literal("Wind Wave Speed"), DenseGrassConfig.INSTANCE.windSpeed)
                    .setDefaultValue(1.2f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.windSpeed = val)
                    .build());

            windCat.addEntry(eb.startFloatField(Text.literal("Wind Wave Scale (0.4 Tight - 2.5 Wide)"), DenseGrassConfig.INSTANCE.waveScale)
                    .setDefaultValue(0.9f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.waveScale = val)
                    .build());

            windCat.addEntry(eb.startBooleanToggle(Text.literal("Entity Collision & Footstep Trails"), DenseGrassConfig.INSTANCE.entityPhysics)
                    .setDefaultValue(true)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.entityPhysics = val)
                    .build());

            windCat.addEntry(eb.startFloatField(Text.literal("Entity Push Force (0.2 Soft - 1.5 Strong)"), DenseGrassConfig.INSTANCE.pushForce)
                    .setDefaultValue(0.78f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.pushForce = val)
                    .build());

            windCat.addEntry(eb.startFloatField(Text.literal("Footstep Trail Recovery (Seconds)"), DenseGrassConfig.INSTANCE.trailRecoverySeconds)
                    .setDefaultValue(4.0f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.trailRecoverySeconds = val)
                    .build());

            // Tab 3: Colors & Visuals
            ConfigCategory colorCat = builder.getOrCreateCategory(Text.literal("Colors & Visuals"));

            colorCat.addEntry(eb.startFloatField(Text.literal("Grass Color Shade (0.5 Dark - 1.1 Light)"), DenseGrassConfig.INSTANCE.grassBrightness)
                    .setDefaultValue(0.85f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassBrightness = val)
                    .build());

            colorCat.addEntry(eb.startFloatField(Text.literal("Root Shadow Depth (0.3 Deep - 0.9 Soft)"), DenseGrassConfig.INSTANCE.rootShadow)
                    .setDefaultValue(0.60f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.rootShadow = val)
                    .build());

            colorCat.addEntry(eb.startFloatField(Text.literal("Sunlit Tip Golden Glow (0.0 Off - 0.5 Warm)"), DenseGrassConfig.INSTANCE.goldenTipTint)
                    .setDefaultValue(0.0f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.goldenTipTint = val)
                    .build());

            colorCat.addEntry(eb.startBooleanToggle(Text.literal("Snowy Biome Frost Tips"), DenseGrassConfig.INSTANCE.snowyFrostTips)
                    .setDefaultValue(true)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.snowyFrostTips = val)
                    .build());

            builder.setSavingRunnable(DenseGrassConfig::save);
            return builder.build();
        };
    }
}
