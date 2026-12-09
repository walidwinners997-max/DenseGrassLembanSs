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

            float windRad = DenseGrassConfig.INSTANCE.windDirection * 0.017453292F;
            float windDirX = MathHelper.cos(windRad);
            float windDirZ = MathHelper.sin(windRad);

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
                                renderBlockGrass(matrices.peek().getPositionMatrix(), buffer, world, pos, time, weatherMultiplier, windDirX, windDirZ, nearbyEntities, checkPhysics, distSq, animateWind);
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
        if (state.isOf(Blocks.GRASS_BLOCK) || state.isOf(Blocks.MOSS_BLOCK) || state.isOf(Blocks.PODZOL) || state.isOf(Blocks.MYCELIUM)) {
            return true;
        }
        return DenseGrassConfig.INSTANCE.growOnDirt && (state.isOf(Blocks.DIRT) || state.isOf(Blocks.COARSE_DIRT) || state.isOf(Blocks.ROOTED_DIRT));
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

    private void renderBlockGrass(Matrix4f matrix, BufferBuilder buffer, World world, BlockPos pos, float time, float weatherMult, float windDirX, float windDirZ, List<Entity> entities, boolean checkPhysics, int distSq, boolean animateWind) {
        DenseGrassConfig cfg = DenseGrassConfig.INSTANCE;
        int bxInt = pos.getX();
        int byInt = pos.getY();
        int bzInt = pos.getZ();
        int baseSeed = (bxInt * 73856093) ^ (byInt * 19349663) ^ (bzInt * 83492791);
        int baseColor = getCachedGrassColor(world, pos);

        float shade = cfg.grassBrightness;
        float rBase = MathHelper.clamp((((baseColor >> 16) & 0xFF) * 0.003921569f) * shade, 0.12f, 0.58f);
        float gBase = MathHelper.clamp((((baseColor >> 8) & 0xFF) * 0.003921569f) * shade, 0.28f, 0.82f);
        float bBase = MathHelper.clamp(((baseColor & 0xFF) * 0.003921569f) * shade, 0.08f, 0.45f);

        GrassStyle style = cfg.grassStyle;
        int blades = cfg.grassDensity;
        if (style == GrassStyle.WILD_MEADOW || style == GrassStyle.RIBBON_FUR) {
            blades = Math.max(1, (int)(blades * 0.70f));
        }
        if (distSq > 2304) {
            blades = Math.max(2, blades >> 2);
        } else if (distSq > 576) {
            blades = Math.max(3, blades >> 1);
        }

        float baseWidth = (style == GrassStyle.RIBBON_FUR ? 0.072f : 0.048f) * cfg.grassThickness;
        float heightScale = cfg.grassHeight;
        float heightVar = MathHelper.clamp(cfg.heightVariation, 0.0f, 1.0f);
        float spread = MathHelper.clamp(cfg.spreadAngle, 0.0f, 1.0f);

        float shadow = MathHelper.clamp(cfg.rootShadow, 0.2f, 1.0f);
        float rBot = rBase * shadow, gBot = gBase * (shadow + 0.05f), bBot = bBase * shadow;

        float gold = MathHelper.clamp(cfg.goldenTipTint, 0.0f, 0.8f);
        float rTop = Math.min(1f, rBase * (1.08f + gold * 0.65f));
        float gTop = Math.min(1f, gBase * (1.12f + gold * 0.35f));
        float bTop = Math.min(1f, bBase * (1.06f - gold * 0.25f));
        float by = byInt + 1.0f;

        float freqScale = 1.0f / Math.max(0.25f, cfg.waveScale);
        float wStrength = cfg.windStrength * weatherMult;
        float pushPower = cfg.pushForce;

        for (int i = 0; i < blades; i++) {
            int s = baseSeed + i * 1664525;
            float bx = bxInt + fastHashFloat(s);
            float bz = bzInt + fastHashFloat(s + 1013904223);
            float rawHeight = ((1.0f - heightVar * 0.5f) + fastHashFloat(s + 374761393) * heightVar) * heightScale;
            float angle = fastHashFloat(s + 668265263) * 6.2831855f;

            float dirX = MathHelper.cos(angle);
            float dirZ = MathHelper.sin(angle);

            float naturalTilt = (spread * 0.65f + fastHashFloat(s + 91234567) * spread * 0.65f) * rawHeight;
            float swayX = dirX * naturalTilt;
            float swayZ = dirZ * naturalTilt;
            float bendDrop = naturalTilt * 0.24f;

            if (animateWind) {
                DenseGrassConfig.WindStyle wStyle = cfg.windStyle;
                float microFlutter = MathHelper.sin(time * 2.4f + i * 1.3f) * 0.03f;

                if (wStyle == DenseGrassConfig.WindStyle.DIRECTIONAL_GUSTS) {
                    float wave1 = 0.5f + 0.5f * MathHelper.sin(time - (bx * 0.14f + bz * 0.09f) * freqScale);
                    float wave2 = 0.5f + 0.5f * MathHelper.sin(time * 0.63f - (bx * 0.07f + bz * 0.05f) * freqScale);
                    float gust = wave1 * 0.65f + wave2 * 0.35f;
                    float lean = (0.42f + gust * 0.24f + microFlutter) * wStrength * rawHeight;
                    swayX += windDirX * lean;
                    swayZ += windDirZ * lean;
                    bendDrop += lean * 0.30f;
                } else if (wStyle == DenseGrassConfig.WindStyle.GENTLE_BREEZE) {
                    float breeze = MathHelper.sin(time * 0.85f - (bx * 0.17f + bz * 0.13f) * freqScale);
                    float lean = (0.08f + breeze * 0.22f + microFlutter) * wStrength * rawHeight;
                    swayX += windDirX * lean;
                    swayZ += windDirZ * lean;
                    bendDrop += Math.abs(lean) * 0.12f;
                } else {
                    float curveOffset = MathHelper.sin(bz * 0.22f * freqScale + time * 0.45f) * 3.8f
                                      + MathHelper.cos(bx * 0.18f * freqScale - time * 0.35f) * 2.4f;
                    float waveFront = 0.5f + 0.5f * MathHelper.sin(time * 1.15f - ((bx * 0.20f + bz * 0.14f) * freqScale + curveOffset * 0.25f));
                    float waveCrest = waveFront * waveFront;
                    float lean = (0.14f + waveCrest * 0.52f + microFlutter) * wStrength * rawHeight;
                    swayX += windDirX * lean;
                    swayZ += windDirZ * lean + MathHelper.sin(time * 0.9f + bx * 0.15f) * 0.06f * rawHeight;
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
                        float push = (1.2f - (1.0f / invDist)) * pushPower;
                        swayX += (float) dx * invDist * push;
                        swayZ += (float) dz * invDist * push;
                        bendDrop += push * 0.28f;
                    }
                }
            }

            float tipY = by + Math.max(0.12f, rawHeight - bendDrop);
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
