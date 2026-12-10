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
                    .setTitle(Text.literal("Dense Grass for LembanSs v1.4"));

            ConfigEntryBuilder eb = builder.entryBuilder();

            // Tab 1: General & Shape (All Sliders!)
            ConfigCategory shapeCat = builder.getOrCreateCategory(Text.literal("General & Shape"));

            shapeCat.addEntry(eb.startBooleanToggle(Text.literal("Enable Dense Grass"), DenseGrassConfig.INSTANCE.enabled)
                    .setDefaultValue(true)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.enabled = val)
                    .build());

            shapeCat.addEntry(eb.startEnumSelector(Text.literal("Grass Shape Style"), DenseGrassConfig.GrassStyle.class, DenseGrassConfig.INSTANCE.grassStyle)
                                        .setDefaultValue(DenseGrassConfig.GrassStyle.PRISMATIC_3D)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassStyle = val)
                    .build());

            shapeCat.addEntry(eb.startIntSlider(Text.literal("Render Distance (Chunks)"), DenseGrassConfig.INSTANCE.renderChunks, 1, 32)
                    .setDefaultValue(3)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.renderChunks = val)
                    .build());

            shapeCat.addEntry(eb.startIntSlider(Text.literal("Grass Density (Blades/Block)"), DenseGrassConfig.INSTANCE.grassDensity, 1, 100)
                    .setDefaultValue(32)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassDensity = val)
                    .build());

            shapeCat.addEntry(eb.startIntSlider(Text.literal("Grass Height (%)"), DenseGrassConfig.INSTANCE.grassHeightPct, 50, 300)
                    .setDefaultValue(135)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassHeightPct = val)
                    .build());

            shapeCat.addEntry(eb.startIntSlider(Text.literal("Height Variation (%)"), DenseGrassConfig.INSTANCE.heightVariationPct, 0, 100)
                    .setDefaultValue(55)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.heightVariationPct = val)
                    .build());

            shapeCat.addEntry(eb.startIntSlider(Text.literal("Natural Patchiness (%)"), DenseGrassConfig.INSTANCE.grassPatchinessPct, 0, 100)
                    .setDefaultValue(25)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassPatchinessPct = val)
                    .build());

            shapeCat.addEntry(eb.startIntSlider(Text.literal("Grass Thickness (%)"), DenseGrassConfig.INSTANCE.grassThicknessPct, 50, 250)
                    .setDefaultValue(135)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassThicknessPct = val)
                    .build());

            shapeCat.addEntry(eb.startIntSlider(Text.literal("Blade Outward Spread (%)"), DenseGrassConfig.INSTANCE.spreadAnglePct, 0, 100)
                    .setDefaultValue(30)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.spreadAnglePct = val)
                    .build());

            shapeCat.addEntry(eb.startBooleanToggle(Text.literal("Grow on Dirt & Coarse Dirt"), DenseGrassConfig.INSTANCE.growOnDirt)
                    .setDefaultValue(false)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.growOnDirt = val)
                    .build());

            shapeCat.addEntry(eb.startBooleanToggle(Text.literal("Hide Vanilla Grass Plants"), DenseGrassConfig.INSTANCE.hideVanillaGrass)
                    .setDefaultValue(true)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.hideVanillaGrass = val)
                    .build());

            // Tab 2: Wind, Physics & Particles (All Sliders!)
            ConfigCategory windCat = builder.getOrCreateCategory(Text.literal("Wind & Particles"));

            windCat.addEntry(eb.startEnumSelector(Text.literal("Wind Motion Style"), DenseGrassConfig.WindStyle.class, DenseGrassConfig.INSTANCE.windStyle)
                    .setDefaultValue(DenseGrassConfig.WindStyle.CLUMP_SWIRL)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.windStyle = val)
                    .build());

            windCat.addEntry(eb.startIntSlider(Text.literal("Wind Distance (Chunks)"), DenseGrassConfig.INSTANCE.windChunks, 0, 32)
                    .setDefaultValue(2)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.windChunks = val)
                    .build());

            windCat.addEntry(eb.startIntSlider(Text.literal("Wind Lean Strength (%)"), DenseGrassConfig.INSTANCE.windStrengthPct, 0, 250)
                    .setDefaultValue(115)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.windStrengthPct = val)
                    .build());

            windCat.addEntry(eb.startIntSlider(Text.literal("Wind Direction (Degrees)"), DenseGrassConfig.INSTANCE.windDirection, 0, 360)
                    .setDefaultValue(30)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.windDirection = val)
                    .build());

            windCat.addEntry(eb.startIntSlider(Text.literal("Wind Wave Speed (%)"), DenseGrassConfig.INSTANCE.windSpeedPct, 10, 300)
                    .setDefaultValue(120)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.windSpeedPct = val)
                    .build());

            windCat.addEntry(eb.startIntSlider(Text.literal("Wind Wave Scale (%)"), DenseGrassConfig.INSTANCE.waveScalePct, 25, 250)
                    .setDefaultValue(90)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.waveScalePct = val)
                    .build());

            windCat.addEntry(eb.startBooleanToggle(Text.literal("Entity Collision & Footstep Trails"), DenseGrassConfig.INSTANCE.entityPhysics)
                    .setDefaultValue(true)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.entityPhysics = val)
                    .build());

            windCat.addEntry(eb.startIntSlider(Text.literal("Entity Push Force (%)"), DenseGrassConfig.INSTANCE.pushForcePct, 10, 200)
                    .setDefaultValue(80)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.pushForcePct = val)
                    .build());

            windCat.addEntry(eb.startIntSlider(Text.literal("Footstep Trail Duration (0.1s)"), DenseGrassConfig.INSTANCE.trailRecoveryPct, 5, 150)
                    .setDefaultValue(40)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.trailRecoveryPct = val)
                    .build());

            windCat.addEntry(eb.startBooleanToggle(Text.literal("Enable Impact & Gust Particles"), DenseGrassConfig.INSTANCE.enableParticles)
                    .setDefaultValue(true)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.enableParticles = val)
                    .build());

            windCat.addEntry(eb.startIntSlider(Text.literal("Particle Burst Amount"), DenseGrassConfig.INSTANCE.particleBurstCount, 1, 40)
                    .setDefaultValue(12)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.particleBurstCount = val)
                    .build());

            // Tab 3: Colors & Gloss Sheen (All Sliders + Color Picker!)
            ConfigCategory colorCat = builder.getOrCreateCategory(Text.literal("Colors & Sheen"));

            colorCat.addEntry(eb.startIntSlider(Text.literal("Overall Brightness (%)"), DenseGrassConfig.INSTANCE.grassBrightnessPct, 40, 140)
                    .setDefaultValue(88)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassBrightnessPct = val)
                    .build());

            colorCat.addEntry(eb.startIntSlider(Text.literal("Root Shadow Depth (%)"), DenseGrassConfig.INSTANCE.rootShadowPct, 20, 100)
                    .setDefaultValue(58)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.rootShadowPct = val)
                    .build());

            colorCat.addEntry(eb.startBooleanToggle(Text.literal("Enable Custom Tip Color"), DenseGrassConfig.INSTANCE.customTipColorEnabled)
                    .setDefaultValue(true)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.customTipColorEnabled = val)
                    .build());

            colorCat.addEntry(eb.startColorField(Text.literal("Grass Tip Color"), DenseGrassConfig.INSTANCE.customTipColor)
                    .setDefaultValue(0x8CE052)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.customTipColor = val)
                    .build());

            colorCat.addEntry(eb.startIntSlider(Text.literal("Tip Color Blend (%)"), DenseGrassConfig.INSTANCE.tipColorBlendPct, 0, 100)
                    .setDefaultValue(35)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.tipColorBlendPct = val)
                    .build());

            colorCat.addEntry(eb.startIntSlider(Text.literal("Clump Color Variation (%)"), DenseGrassConfig.INSTANCE.colorVariationPct, 0, 60)
                    .setDefaultValue(22)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.colorVariationPct = val)
                    .build());
colorCat.addEntry(eb.startIntSlider(Text.literal("Sunlit Grass Sheen / Gloss (%)"), DenseGrassConfig.INSTANCE.sheenIntensityPct, 0, 150)
.setDefaultValue(45)
.setSaveConsumer(val -> DenseGrassConfig.INSTANCE.sheenIntensityPct = val)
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
