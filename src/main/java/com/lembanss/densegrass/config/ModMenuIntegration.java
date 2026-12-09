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
                    .setTitle(Text.literal("Dense Grass for LembanSs"));

            ConfigCategory general = builder.getOrCreateCategory(Text.literal("General Settings"));
            ConfigEntryBuilder entryBuilder = builder.entryBuilder();

            general.addEntry(entryBuilder.startBooleanToggle(Text.literal("Enable Dense Grass"), DenseGrassConfig.INSTANCE.enabled)
                    .setDefaultValue(true)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.enabled = val)
                    .build());

            general.addEntry(entryBuilder.startEnumSelector(Text.literal("Grass Shape Style"), DenseGrassConfig.GrassStyle.class, DenseGrassConfig.INSTANCE.grassStyle)
                    .setDefaultValue(DenseGrassConfig.GrassStyle.RIBBON_FUR)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassStyle = val)
                    .build());

            general.addEntry(entryBuilder.startEnumSelector(Text.literal("Wind Motion Style"), DenseGrassConfig.WindStyle.class, DenseGrassConfig.INSTANCE.windStyle)
                    .setDefaultValue(DenseGrassConfig.WindStyle.CURVED_WAVEFRONT)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.windStyle = val)
                    .build());

            general.addEntry(entryBuilder.startIntSlider(Text.literal("Grass Render Distance (Chunks)"), DenseGrassConfig.INSTANCE.renderChunks, 1, 32)
                    .setDefaultValue(3)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.renderChunks = val)
                    .build());

            general.addEntry(entryBuilder.startIntSlider(Text.literal("Wind Animation Distance (Chunks)"), DenseGrassConfig.INSTANCE.windChunks, 0, 32)
                    .setDefaultValue(2)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.windChunks = val)
                    .build());

            general.addEntry(entryBuilder.startIntSlider(Text.literal("Grass Density (Blades/Block)"), DenseGrassConfig.INSTANCE.grassDensity, 1, 100)
                    .setDefaultValue(24)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassDensity = val)
                    .build());

            general.addEntry(entryBuilder.startFloatField(Text.literal("Grass Height Multiplier"), DenseGrassConfig.INSTANCE.grassHeight)
                    .setDefaultValue(1.35f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassHeight = val)
                    .build());

            general.addEntry(entryBuilder.startFloatField(Text.literal("Grass Thickness Multiplier"), DenseGrassConfig.INSTANCE.grassThickness)
                    .setDefaultValue(1.4f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassThickness = val)
                    .build());

            general.addEntry(entryBuilder.startFloatField(Text.literal("Grass Color Shade (0.5 Dark - 1.1 Light)"), DenseGrassConfig.INSTANCE.grassBrightness)
                    .setDefaultValue(0.82f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassBrightness = val)
                    .build());

            general.addEntry(entryBuilder.startFloatField(Text.literal("Wind Wave Speed"), DenseGrassConfig.INSTANCE.windSpeed)
                    .setDefaultValue(1.2f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.windSpeed = val)
                    .build());

            general.addEntry(entryBuilder.startBooleanToggle(Text.literal("Entity Collision Physics"), DenseGrassConfig.INSTANCE.entityPhysics)
                    .setDefaultValue(true)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.entityPhysics = val)
                    .build());

            general.addEntry(entryBuilder.startBooleanToggle(Text.literal("Hide Vanilla Grass Plants"), DenseGrassConfig.INSTANCE.hideVanillaGrass)
                    .setDefaultValue(true)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.hideVanillaGrass = val)
                    .build());

            builder.setSavingRunnable(DenseGrassConfig::save);
            return builder.build();
        };
    }
}
