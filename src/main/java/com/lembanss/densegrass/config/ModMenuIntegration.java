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

            general.addEntry(entryBuilder.startIntSlider(Text.literal("Grass Density (Blades/Block)"), DenseGrassConfig.INSTANCE.grassDensity, 1, 16)
                    .setDefaultValue(10)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassDensity = val)
                    .build());

            general.addEntry(entryBuilder.startFloatField(Text.literal("Grass Height Multiplier"), DenseGrassConfig.INSTANCE.grassHeight)
                    .setDefaultValue(1.35f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.grassHeight = val)
                    .build());

            general.addEntry(entryBuilder.startFloatField(Text.literal("Wind Wave Speed"), DenseGrassConfig.INSTANCE.windSpeed)
                    .setDefaultValue(1.2f)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.windSpeed = val)
                    .build());

            general.addEntry(entryBuilder.startBooleanToggle(Text.literal("Entity Collision Physics"), DenseGrassConfig.INSTANCE.entityPhysics)
                    .setDefaultValue(true)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.entityPhysics = val)
                    .build());

            general.addEntry(entryBuilder.startBooleanToggle(Text.literal("Use Custom Grass Color"), DenseGrassConfig.INSTANCE.useCustomColor)
                    .setDefaultValue(false)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.useCustomColor = val)
                    .build());

            general.addEntry(entryBuilder.startColorField(Text.literal("Custom Grass Color"), DenseGrassConfig.INSTANCE.customColorHex)
                    .setDefaultValue(0x79C05A)
                    .setSaveConsumer(val -> DenseGrassConfig.INSTANCE.customColorHex = val)
                    .build());

            builder.setSavingRunnable(DenseGrassConfig::save);
            return builder.build();
        };
    }
}
