 package com.lembanss.densegrass;

import com.lembanss.densegrass.config.DenseGrassConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import java.util.List;
import java.util.Random;

public class DenseGrassClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        DenseGrassConfig.load();

        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            if (!DenseGrassConfig.INSTANCE.enabled) return;
            MinecraftClient client = MinecraftClient.getInstance();
            World world = client.world;
            Entity cameraEntity = client.getCameraEntity();
            if (world == null || cameraEntity == null) return;

            Vec3d camPos = context.camera().getPos();
            MatrixStack matrices = context.matrixStack();
            if (matrices == null) return;

            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);

            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

            BlockPos center = cameraEntity.getBlockPos();
            int radius = 20;
            float tickDelta = context.tickCounter().getTickDelta(true);
            float time = (world.getTime() + tickDelta) * 0.05f * DenseGrassConfig.INSTANCE.windSpeed;
            List<Entity> nearbyEntities = DenseGrassConfig.INSTANCE.entityPhysics ?
                    world.getOtherEntities(null, cameraEntity.getBoundingBox().expand(radius)) : List.of();

            BlockPos.Mutable pos = new BlockPos.Mutable();
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + z * z > radius * radius) continue;
                    for (int y = -6; y <= 6; y++) {
                        pos.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                        if (world.getBlockState(pos).isOf(Blocks.GRASS_BLOCK) && world.getBlockState(pos.up()).isAir()) {
                            renderBlockGrass(matrices.peek().getPositionMatrix(), buffer, world, pos, time, nearbyEntities);
                        }
                    }
                }
            }

            BuiltBuffer built = buffer.endNullable();
            if (built != null) {
                BufferRenderer.drawWithGlobalProgram(built);
            }

            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            matrices.pop();
        });
    }

    private void renderBlockGrass(Matrix4f matrix, BufferBuilder buffer, World world, BlockPos pos, float time, List<Entity> entities) {
        long seed = MathHelper.hashCode(pos.getX(), pos.getY(), pos.getZ());
        Random rand = new Random(seed);
        int baseColor = DenseGrassConfig.INSTANCE.useCustomColor ?
                DenseGrassConfig.INSTANCE.customColorHex : world.getBiome(pos).value().getGrassColorAt(pos.getX(), pos.getZ());

        float rBase = ((baseColor >> 16) & 0xFF) / 255.0f;
        float gBase = ((baseColor >> 8) & 0xFF) / 255.0f;
        float bBase = (baseColor & 0xFF) / 255.0f;

        int blades = DenseGrassConfig.INSTANCE.grassDensity;
        for (int i = 0; i < blades; i++) {
            float bx = pos.getX() + rand.nextFloat();
            float by = pos.getY() + 1.0f;
            float bz = pos.getZ() + rand.nextFloat();

            float height = (0.55f + rand.nextFloat() * 0.45f) * DenseGrassConfig.INSTANCE.grassHeight;
            float width = 0.055f;
            float angle = rand.nextFloat() * (float) Math.PI * 2.0f;

            float wave = MathHelper.sin(time + bx * 0.35f + bz * 0.25f) * 0.28f;
            float swayX = wave;
            float swayZ = MathHelper.cos(time * 0.8f + bz * 0.3f) * 0.18f;

            for (Entity e : entities) {
                double dx = bx - e.getX();
                double dz = bz - e.getZ();
                double dy = Math.abs(by - e.getY());
                double distSq = dx * dx + dz * dz;
                if (dy < 1.5 && distSq < 1.44 && distSq > 0.001) {
                    float push = (1.2f - (float) Math.sqrt(distSq)) * 0.65f;
                    swayX += (float) (dx / Math.sqrt(distSq)) * push;
                    swayZ += (float) (dz / Math.sqrt(distSq)) * push;
                }
            }

            float dx = MathHelper.cos(angle) * width;
            float dz = MathHelper.sin(angle) * width;

            buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBase * 0.85f, gBase * 0.85f, bBase * 0.85f, 1.0f);
            buffer.vertex(matrix, bx + dx, by, bz + dz).color(rBase * 0.85f, gBase * 0.85f, bBase * 0.85f, 1.0f);
            buffer.vertex(matrix, bx + swayX, by + height, bz + swayZ).color(Math.min(1f, rBase * 1.18f), Math.min(1f, gBase * 1.18f), Math.min(1f, bBase * 1.18f), 1.0f);
        }
    }
}
