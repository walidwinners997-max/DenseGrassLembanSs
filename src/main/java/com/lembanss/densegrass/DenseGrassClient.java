package com.lembanss.densegrass;

import com.lembanss.densegrass.config.DenseGrassConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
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
            int renderRadius = MathHelper.clamp(DenseGrassConfig.INSTANCE.renderChunks, 1, 32) * 16;
            int windRadius = MathHelper.clamp(DenseGrassConfig.INSTANCE.windChunks, 0, 32) * 16;
            int windRadiusSq = windRadius * windRadius;

            float tickDelta = context.tickCounter().getTickDelta(true);
            float time = (world.getTime() + tickDelta) * 0.045f * DenseGrassConfig.INSTANCE.windSpeed;
            List<Entity> nearbyEntities = DenseGrassConfig.INSTANCE.entityPhysics ?
                    world.getOtherEntities(null, cameraEntity.getBoundingBox().expand(Math.min(renderRadius, 32))) : List.of();

            BlockPos.Mutable pos = new BlockPos.Mutable();
            for (int x = -renderRadius; x <= renderRadius; x++) {
                for (int z = -renderRadius; z <= renderRadius; z++) {
                    int distSq = x * x + z * z;
                    if (distSq > renderRadius * renderRadius) continue;
                    boolean animateWind = distSq <= windRadiusSq;

                    for (int y = -8; y <= 8; y++) {
                        pos.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                        BlockState state = world.getBlockState(pos);
                        if (isGrassyGround(state)) {
                            BlockState above = world.getBlockState(pos.up());
                            if (above.isAir() || isVanillaGrassPlant(above)) {
                                renderBlockGrass(matrices.peek().getPositionMatrix(), buffer, world, pos, time, nearbyEntities, distSq, animateWind);
                            }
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

    private boolean isGrassyGround(BlockState state) {
        return state.isOf(Blocks.GRASS_BLOCK) || state.isOf(Blocks.MOSS_BLOCK) || state.isOf(Blocks.PODZOL) || state.isOf(Blocks.MYCELIUM);
    }

    private boolean isVanillaGrassPlant(BlockState state) {
        return state.isOf(Blocks.SHORT_GRASS) || state.isOf(Blocks.TALL_GRASS) || state.isOf(Blocks.FERN) || state.isOf(Blocks.LARGE_FERN);
    }

    private void renderBlockGrass(Matrix4f matrix, BufferBuilder buffer, World world, BlockPos pos, float time, List<Entity> entities, int distSq, boolean animateWind) {
        long seed = MathHelper.hashCode(pos.getX(), pos.getY(), pos.getZ());
        Random rand = new Random(seed);
        int baseColor = world.getBiome(pos).value().getGrassColorAt(pos.getX(), pos.getZ());

        float shade = DenseGrassConfig.INSTANCE.grassBrightness;
        float rBase = MathHelper.clamp((((baseColor >> 16) & 0xFF) / 255.0f) * shade, 0.12f, 0.55f);
        float gBase = MathHelper.clamp((((baseColor >> 8) & 0xFF) / 255.0f) * shade, 0.28f, 0.78f);
        float bBase = MathHelper.clamp(((baseColor & 0xFF) / 255.0f) * shade, 0.08f, 0.42f);

        int blades = DenseGrassConfig.INSTANCE.grassDensity;
        if (distSq > 2304) {
            blades = Math.max(2, blades / 4);
        } else if (distSq > 576) {
            blades = Math.max(4, blades / 2);
        }

        float width = 0.055f * DenseGrassConfig.INSTANCE.grassThickness;

        for (int i = 0; i < blades; i++) {
            float bx = pos.getX() + rand.nextFloat();
            float by = pos.getY() + 1.0f;
            float bz = pos.getZ() + rand.nextFloat();

            float height = (0.55f + rand.nextFloat() * 0.45f) * DenseGrassConfig.INSTANCE.grassHeight;
            float angle = rand.nextFloat() * (float) Math.PI * 2.0f;
            float bladePhase = rand.nextFloat() * 6.28f;

            float swayX = 0.0f;
            float swayZ = 0.0f;

            if (animateWind) {
                float mainGust = MathHelper.sin(time * 0.9f - bx * 0.16f - bz * 0.11f);
                float secondaryWave = MathHelper.sin(time * 1.45f - bx * 0.28f + bz * 0.21f) * 0.5f;
                float microFlutter = MathHelper.cos(time * 2.7f + bladePhase) * 0.18f;
                float gustStrength = 0.5f + 0.5f * MathHelper.sin(time * 0.35f - bx * 0.06f);

                float totalFlow = (mainGust + secondaryWave) * gustStrength + microFlutter;
                swayX = 0.14f + totalFlow * 0.24f;
                swayZ = 0.06f + (secondaryWave * 0.16f) + MathHelper.sin(time * 2.1f + bladePhase) * 0.05f;
            }

            if (distSq <= 1024) {
                for (Entity e : entities) {
                    double dx = bx - e.getX();
                    double dz = bz - e.getZ();
                    double dy = Math.abs(by - e.getY());
                    double eDistSq = dx * dx + dz * dz;
                    if (dy < 1.5 && eDistSq < 1.44 && eDistSq > 0.001) {
                        float push = (1.2f - (float) Math.sqrt(eDistSq)) * 0.68f;
                        swayX += (float) (dx / Math.sqrt(eDistSq)) * push;
                        swayZ += (float) (dz / Math.sqrt(eDistSq)) * push;
                    }
                }
            }

            float dx = MathHelper.cos(angle) * width;
            float dz = MathHelper.sin(angle) * width;

            float midX = bx + swayX * 0.38f;
            float midY = by + height * 0.52f;
            float midZ = bz + swayZ * 0.38f;

            float rMid = rBase * 0.92f;
            float gMid = gBase * 0.95f;
            float bMid = bBase * 0.92f;

            float rTip = Math.min(1f, rBase * 1.08f);
            float gTip = Math.min(1f, gBase * 1.12f);
            float bTip = Math.min(1f, bBase * 1.06f);

            // Lower flexible stem segment
            buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBase * 0.70f, gBase * 0.74f, bBase * 0.70f, 1.0f);
            buffer.vertex(matrix, bx + dx, by, bz + dz).color(rBase * 0.70f, gBase * 0.74f, bBase * 0.70f, 1.0f);
            buffer.vertex(matrix, midX + dx * 0.45f, midY, midZ + dz * 0.45f).color(rMid, gMid, bMid, 1.0f);

            buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBase * 0.70f, gBase * 0.74f, bBase * 0.70f, 1.0f);
            buffer.vertex(matrix, midX + dx * 0.45f, midY, midZ + dz * 0.45f).color(rMid, gMid, bMid, 1.0f);
            buffer.vertex(matrix, midX - dx * 0.45f, midY, midZ - dz * 0.45f).color(rMid, gMid, bMid, 1.0f);

            // Upper curved tip segment
            buffer.vertex(matrix, midX - dx * 0.45f, midY, midZ - dz * 0.45f).color(rMid, gMid, bMid, 1.0f);
            buffer.vertex(matrix, midX + dx * 0.45f, midY, midZ + dz * 0.45f).color(rMid, gMid, bMid, 1.0f);
            buffer.vertex(matrix, bx + swayX, by + height, bz + swayZ).color(rTip, gTip, bTip, 1.0f);
        }
    }
}
