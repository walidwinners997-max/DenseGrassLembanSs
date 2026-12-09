package com.lembanss.densegrass;

import com.lembanss.densegrass.config.DenseGrassConfig;
import com.lembanss.densegrass.config.DenseGrassConfig.GrassStyle;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DenseGrassClient implements ClientModInitializer {
    private static final Map<Long, Integer> BIOME_COLOR_CACHE = new HashMap<>(512);
    private static long lastCacheClearTick = 0;

    @Override
    public void onInitializeClient() {
        DenseGrassConfig.load();

        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            if (!DenseGrassConfig.INSTANCE.enabled) return;
            MinecraftClient client = MinecraftClient.getInstance();
            World world = client.world;
            Entity cameraEntity = client.getCameraEntity();
            if (world == null || cameraEntity == null) return;

            long worldTime = world.getTime();
            if (worldTime - lastCacheClearTick > 300) {
                BIOME_COLOR_CACHE.clear();
                lastCacheClearTick = worldTime;
            }

            float weatherMultiplier = 1.0f;
            if (world.isThundering()) {
                weatherMultiplier = 2.15f;
            } else if (world.isRaining()) {
                weatherMultiplier = 1.60f;
            }

            Vec3d camPos = context.camera().getPos();
            float yawRad = context.camera().getYaw() * 0.017453292F;
            double lookX = -MathHelper.sin(yawRad);
            double lookZ = MathHelper.cos(yawRad);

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
            int renderRadiusSq = renderRadius * renderRadius;
            int windRadius = MathHelper.clamp(DenseGrassConfig.INSTANCE.windChunks, 0, 32) * 16;
            int windRadiusSq = windRadius * windRadius;

            float tickDelta = context.tickCounter().getTickDelta(true);
            float time = (worldTime + tickDelta) * 0.055f * DenseGrassConfig.INSTANCE.windSpeed * (weatherMultiplier > 1.0f ? 1.25f : 1.0f);
            List<Entity> nearbyEntities = DenseGrassConfig.INSTANCE.entityPhysics ?
                    world.getOtherEntities(null, cameraEntity.getBoundingBox().expand(Math.min(renderRadius, 32))) : List.of();
            boolean hasEntities = !nearbyEntities.isEmpty();

            BlockPos.Mutable pos = new BlockPos.Mutable();
            for (int x = -renderRadius; x <= renderRadius; x++) {
                int xSq = x * x;
                for (int z = -renderRadius; z <= renderRadius; z++) {
                    int distSq = xSq + z * z;
                    if (distSq > renderRadiusSq) continue;

                    if (distSq > 36) {
                        double dot = x * lookX + z * lookZ;
                        if (dot < -Math.sqrt(distSq) * 0.30) continue;
                    }

                    boolean animateWind = distSq <= windRadiusSq;
                    boolean checkPhysics = hasEntities && distSq <= 1024;
                    int wx = center.getX() + x;
                    int wz = center.getZ() + z;

                    for (int y = -32; y <= 32; y++) {
                        int wy = center.getY() + y;
                        pos.set(wx, wy, wz);
                        BlockState state = world.getBlockState(pos);
                        if (isGrassyGround(state)) {
                            pos.setY(wy + 1);
                            BlockState above = world.getBlockState(pos);
                            if (above.isAir() || isVanillaGrassPlant(above)) {
                                pos.setY(wy);
                                renderBlockGrass(matrices.peek().getPositionMatrix(), buffer, world, pos, time, weatherMultiplier, nearbyEntities, checkPhysics, distSq, animateWind);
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
    private static boolean isGrassyGround(BlockState state) {
        return state.isOf(Blocks.GRASS_BLOCK) || state.isOf(Blocks.MOSS_BLOCK) || state.isOf(Blocks.PODZOL) || state.isOf(Blocks.MYCELIUM);
    }

    private static boolean isVanillaGrassPlant(BlockState state) {
        return state.isOf(Blocks.SHORT_GRASS) || state.isOf(Blocks.TALL_GRASS) || state.isOf(Blocks.FERN) || state.isOf(Blocks.LARGE_FERN);
    }

    private static int getCachedGrassColor(World world, BlockPos pos) {
        long key = (((long) (pos.getX() >> 2)) << 32) ^ ((pos.getZ() >> 2) & 0xFFFFFFFFL);
        Integer cached = BIOME_COLOR_CACHE.get(key);
        if (cached != null) return cached;
        int color = world.getBiome(pos).value().getGrassColorAt(pos.getX(), pos.getZ());
        BIOME_COLOR_CACHE.put(key, color);
        return color;
    }

    private static float fastHashFloat(int seed) {
        seed ^= seed << 13;
        seed ^= seed >>> 17;
        seed ^= seed << 5;
        return (seed & 0x7FFFFFFF) * 4.6566129E-10f;
    }

        private void renderBlockGrass(Matrix4f matrix, BufferBuilder buffer, World world, BlockPos pos, float time, float weatherMult, List<Entity> entities, boolean checkPhysics, int distSq, boolean animateWind) {
        int bxInt = pos.getX();
        int byInt = pos.getY();
        int bzInt = pos.getZ();
        int baseSeed = (bxInt * 73856093) ^ (byInt * 19349663) ^ (bzInt * 83492791);
        int baseColor = getCachedGrassColor(world, pos);

        float shade = DenseGrassConfig.INSTANCE.grassBrightness;
        float rBase = MathHelper.clamp((((baseColor >> 16) & 0xFF) * 0.003921569f) * shade, 0.12f, 0.55f);
        float gBase = MathHelper.clamp((((baseColor >> 8) & 0xFF) * 0.003921569f) * shade, 0.28f, 0.78f);
        float bBase = MathHelper.clamp(((baseColor & 0xFF) * 0.003921569f) * shade, 0.08f, 0.42f);

        GrassStyle style = DenseGrassConfig.INSTANCE.grassStyle;
        int blades = DenseGrassConfig.INSTANCE.grassDensity;
        if (style == GrassStyle.WILD_MEADOW || style == GrassStyle.RIBBON_FUR) {
            blades = Math.max(1, (int)(blades * 0.70f));
        }
        if (distSq > 2304) {
            blades = Math.max(2, blades >> 2);
        } else if (distSq > 576) {
            blades = Math.max(3, blades >> 1);
        }

        float baseWidth = (style == GrassStyle.RIBBON_FUR ? 0.072f : 0.048f) * DenseGrassConfig.INSTANCE.grassThickness;
        float heightScale = DenseGrassConfig.INSTANCE.grassHeight;

        float rBot = rBase * 0.62f, gBot = gBase * 0.68f, bBot = bBase * 0.62f;
        float rTop = Math.min(1f, rBase * 1.08f), gTop = Math.min(1f, gBase * 1.12f), bTop = Math.min(1f, bBase * 1.06f);
        float by = byInt + 1.0f;

        for (int i = 0; i < blades; i++) {
            int s = baseSeed + i * 1664525;
            float bx = bxInt + fastHashFloat(s);
            float bz = bzInt + fastHashFloat(s + 1013904223);
            float rawHeight = (0.52f + fastHashFloat(s + 374761393) * 0.48f) * heightScale;
            float angle = fastHashFloat(s + 668265263) * 6.2831855f;

            float dirX = MathHelper.cos(angle);
            float dirZ = MathHelper.sin(angle);

            // Natural 360-degree outward fur tilt (gives the soft carpet look from above)
            float naturalTilt = (0.14f + fastHashFloat(s + 91234567) * 0.16f) * rawHeight;
            float swayX = dirX * naturalTilt;
            float swayZ = dirZ * naturalTilt;
            float bendDrop = naturalTilt * 0.25f;

                        if (animateWind) {
                DenseGrassConfig.WindStyle wStyle = DenseGrassConfig.INSTANCE.windStyle;
                float microFlutter = MathHelper.sin(time * 2.4f + i * 1.3f) * 0.03f;

                if (wStyle == DenseGrassConfig.WindStyle.DIRECTIONAL_GUSTS) {
                    float wave1 = 0.5f + 0.5f * MathHelper.sin(time - (bx * 0.14f + bz * 0.09f));
                    float wave2 = 0.5f + 0.5f * MathHelper.sin(time * 0.63f - (bx * 0.07f + bz * 0.05f));
                    float gust = wave1 * 0.65f + wave2 * 0.35f;
                    float lean = (0.42f * weatherMult + gust * 0.24f * weatherMult + microFlutter) * rawHeight;
                    swayX += lean * 0.92f;
                    swayZ += lean * 0.38f;
                    bendDrop += lean * 0.30f;
                } else if (wStyle == DenseGrassConfig.WindStyle.GENTLE_BREEZE) {
                    float breezeX = MathHelper.sin(time * 0.85f - bx * 0.17f - bz * 0.13f);
                    float breezeZ = MathHelper.cos(time * 1.13f - bz * 0.21f + bx * 0.11f);
                    swayX += (0.08f + breezeX * 0.20f * weatherMult + microFlutter) * rawHeight;
                    swayZ += (0.04f + breezeZ * 0.15f * weatherMult) * rawHeight;
                    bendDrop += Math.abs(breezeX) * 0.08f * rawHeight;
                } else {
                    // CURVED_WAVEFRONT (S-Wave)
                    float curveOffset = MathHelper.sin(bz * 0.22f + time * 0.45f) * 3.8f
                                      + MathHelper.cos(bx * 0.18f - time * 0.35f) * 2.4f;
                    float waveFront = 0.5f + 0.5f * MathHelper.sin(time * 1.15f - (bx * 0.20f + bz * 0.14f + curveOffset * 0.25f));
                    float waveCrest = waveFront * waveFront;
                    float lean = (0.14f + waveCrest * 0.52f * weatherMult + microFlutter) * rawHeight;
                    swayX += lean * 0.85f;
                    swayZ += lean * 0.45f + MathHelper.sin(time * 0.9f + bx * 0.15f) * 0.08f * rawHeight;
                    bendDrop += lean * 0.30f;
                }
            }


            if (checkPhysics) {
                for (int eIdx = 0; eIdx < entities.size(); eIdx++) {
                    Entity e = entities.get(eIdx);
                    double dx = bx - e.getX();
                    double dz = bz - e.getZ();
                    double dy = Math.abs(by - e.getY());
                    double eDistSq = dx * dx + dz * dz;
                    if (dy < 1.5 && eDistSq < 1.44 && eDistSq > 0.001) {
                        float invDist = 1.0f / (float) Math.sqrt(eDistSq);
                        float push = (1.2f - (1.0f / invDist)) * 0.72f;
                        swayX += (float) dx * invDist * push;
                        swayZ += (float) dz * invDist * push;
                        bendDrop += push * 0.28f;
                    }
                }
            }

            float tipY = by + Math.max(0.14f, rawHeight - bendDrop);
            float dx = dirX * baseWidth;
            float dz = dirZ * baseWidth;

            if (style == GrassStyle.RIBBON_FUR) {
                float tipDx = dx * 0.35f;
                float tipDz = dz * 0.35f;

                buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + dx, by, bz + dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + swayX + tipDx, tipY, bz + swayZ + tipDz).color(rTop, gTop, bTop, 1.0f);

                buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + swayX + tipDx, tipY, bz + swayZ + tipDz).color(rTop, gTop, bTop, 1.0f);
                buffer.vertex(matrix, bx + swayX - tipDx, tipY, bz + swayZ - tipDz).color(rTop, gTop, bTop, 1.0f);
            } else if (style == GrassStyle.WILD_MEADOW) {
                float lean = 0.12f;
                buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + dx, by, bz + dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx - dz * 1.4f + swayX - lean, tipY, bz + dx * 1.4f + swayZ).color(rTop, gTop, bTop, 1.0f);

                buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + dx, by, bz + dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + dz * 1.4f + swayX + lean, tipY * 0.96f, bz - dx * 1.4f + swayZ).color(rTop, gTop, bTop, 1.0f);
            } else {
                buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + dx, by, bz + dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + swayX, tipY, bz + swayZ).color(rTop, gTop, bTop, 1.0f);
            }
        }
    }
}
