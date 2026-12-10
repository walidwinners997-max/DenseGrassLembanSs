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
import net.minecraft.world.biome.Biome;
import org.joml.Matrix4f;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class DenseGrassClient implements ClientModInitializer {
    private static final Map<Long, Integer> BIOME_COLOR_CACHE = new HashMap<>(512);
    private static final Map<Long, Boolean> SNOW_BIOME_CACHE = new HashMap<>(512);
    private static final Map<Long, long[]> FOOTSTEP_TRAILS = new HashMap<>(256);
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
                SNOW_BIOME_CACHE.clear();
                lastCacheClearTick = worldTime;
            }

            long recoveryTicks = (long) (MathHelper.clamp(DenseGrassConfig.INSTANCE.trailRecoverySeconds, 0.5f, 20.0f) * 20.0f);
            if (!FOOTSTEP_TRAILS.isEmpty() && (worldTime & 7) == 0) {
                Iterator<Map.Entry<Long, long[]>> it = FOOTSTEP_TRAILS.entrySet().iterator();
                while (it.hasNext()) {
                    if (worldTime - it.next().getValue()[0] > recoveryTicks) {
                        it.remove();
                    }
                }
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
                    boolean checkPhysics = DenseGrassConfig.INSTANCE.entityPhysics && distSq <= 1024;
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
                                renderBlockGrass(matrices.peek().getPositionMatrix(), buffer, world, pos, worldTime, recoveryTicks, time, weatherMultiplier, windDirX, windDirZ, nearbyEntities, hasEntities && checkPhysics, checkPhysics, distSq, animateWind);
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
        Biome biome = world.getBiome(pos).value();
        int color = biome.getGrassColorAt(pos.getX(), pos.getZ());
        BIOME_COLOR_CACHE.put(key, color);
        SNOW_BIOME_CACHE.put(key, biome.getTemperature() < 0.15f);
        return color;
    }

    private static boolean isSnowyBiome(BlockPos pos) {
        long key = (((long) (pos.getX() >> 2)) << 32) ^ ((pos.getZ() >> 2) & 0xFFFFFFFFL);
        Boolean snow = SNOW_BIOME_CACHE.get(key);
        return snow != null && snow;
    }

    private static float fastHashFloat(int seed) {
        seed ^= seed << 13;
        seed ^= seed >>> 17;
        seed ^= seed << 5;
        return (seed & 0x7FFFFFFF) * 4.6566129E-10f;
    }

    private void renderBlockGrass(Matrix4f matrix, BufferBuilder buffer, World world, BlockPos pos, long worldTime, long recoveryTicks, float time, float weatherMult, float windDirX, float windDirZ, List<Entity> entities, boolean hasEntities, boolean checkTrail, int distSq, boolean animateWind) {
        DenseGrassConfig cfg = DenseGrassConfig.INSTANCE;
        int bxInt = pos.getX();
        int byInt = pos.getY();
        int bzInt = pos.getZ();
        int baseSeed = (bxInt * 73856093) ^ (byInt * 19349663) ^ (bzInt * 83492791);

        float patchiness = MathHelper.clamp(cfg.grassPatchiness, 0.0f, 1.0f);
        float patchFactor = 1.0f;
        if (patchiness > 0.01f) {
            float clumpWave = 0.5f + 0.5f * MathHelper.sin(bxInt * 0.28f + MathHelper.cos(bzInt * 0.24f) * 2.0f) * MathHelper.cos(bzInt * 0.26f);
            patchFactor = MathHelper.clamp(1.0f - patchiness * (1.0f - clumpWave * 1.35f), 0.12f, 1.0f);
        }

        int baseColor = getCachedGrassColor(world, pos);
        float shade = cfg.grassBrightness;
        float rBase = MathHelper.clamp((((baseColor >> 16) & 0xFF) * 0.003921569f) * shade, 0.12f, 0.58f);
        float gBase = MathHelper.clamp((((baseColor >> 8) & 0xFF) * 0.003921569f) * shade, 0.28f, 0.82f);
        float bBase = MathHelper.clamp(((baseColor & 0xFF) * 0.003921569f) * shade, 0.08f, 0.45f);

        GrassStyle style = cfg.grassStyle;
        int blades = Math.max(1, (int) (cfg.grassDensity * patchFactor));
        if (style == GrassStyle.WILD_MEADOW || style == GrassStyle.RIBBON_FUR) {
            blades = Math.max(1, (int) (blades * 0.70f));
        }
        if (distSq > 2304) {
            blades = Math.max(2, blades >> 2);
        } else if (distSq > 576) {
            blades = Math.max(3, blades >> 1);
        }

        float baseWidth = (style == GrassStyle.RIBBON_FUR ? 0.072f : 0.048f) * cfg.grassThickness;
        float heightScale = cfg.grassHeight * (0.75f + 0.25f * patchFactor);
        float heightVar = MathHelper.clamp(cfg.heightVariation, 0.0f, 1.0f);
        float spread = MathHelper.clamp(cfg.spreadAngle, 0.0f, 1.0f);

        float shadow = MathHelper.clamp(cfg.rootShadow, 0.2f, 1.0f);
        float rBot = rBase * shadow, gBot = gBase * (shadow + 0.05f), bBot = bBase * shadow;

        float gold = MathHelper.clamp(cfg.goldenTipTint, 0.0f, 0.8f);
        float rTop = Math.min(1f, rBase * (1.08f + gold * 0.65f));
        float gTop = Math.min(1f, gBase * (1.12f + gold * 0.35f));
        float bTop = Math.min(1f, bBase * (1.06f - gold * 0.25f));

        if (cfg.snowyFrostTips && isSnowyBiome(pos)) {
            float frost = world.isRaining() ? 0.68f : 0.45f;
            rTop = MathHelper.lerp(frost, rTop, 0.94f);
            gTop = MathHelper.lerp(frost, gTop, 0.96f);
            bTop = MathHelper.lerp(frost, bTop, 1.00f);
        }

        float by = byInt + 1.0f;

        float colX = 0.0f;
        float colZ = 0.0f;
        float colDrop = 0.0f;
        float pushPower = cfg.pushForce;
        long posKey = pos.asLong();

        if (hasEntities) {
            float blockCenterX = bxInt + 0.5f;
            float blockCenterZ = bzInt + 0.5f;
            for (int eIdx = 0; eIdx < entities.size(); eIdx++) {
                Entity e = entities.get(eIdx);
                double dx = blockCenterX - e.getX();
                double dz = blockCenterZ - e.getZ();
                double dy = Math.abs(by - e.getY());
                double eDistSq = dx * dx + dz * dz;
                if (dy < 1.5 && eDistSq < 1.96 && eDistSq > 0.001) {
                    float invDist = 1.0f / (float) Math.sqrt(eDistSq);
                    float push = (1.4f - (1.0f / invDist)) * pushPower;
                    float px = (float) dx * invDist * push;
                    float pz = (float) dz * invDist * push;
                    colX += px;
                    colZ += pz;
                    colDrop += push * 0.32f;

                    if (eDistSq < 0.85 && recoveryTicks > 10) {
                        FOOTSTEP_TRAILS.put(posKey, new long[]{worldTime, Float.floatToIntBits(px), Float.floatToIntBits(pz)});
                    }
                }
            }
        } else if (checkTrail && recoveryTicks > 10) {
            long[] trail = FOOTSTEP_TRAILS.get(posKey);
            if (trail != null) {
                long elapsed = worldTime - trail[0];
                if (elapsed < recoveryTicks) {
                    float fade = 1.0f - ((float) elapsed / (float) recoveryTicks);
                    fade *= fade;
                    float tpx = Float.intBitsToFloat((int) trail[1]) * fade * 0.75f;
                    float tpz = Float.intBitsToFloat((int) trail[2]) * fade * 0.75f;
                    colX += tpx;
                    colZ += tpz;
                    colDrop += (Math.abs(tpx) + Math.abs(tpz)) * 0.35f;
                }
            }
        }
        float freqScale = 1.0f / Math.max(0.25f, cfg.waveScale);
        float wStrength = cfg.windStrength * weatherMult;
        DenseGrassConfig.WindStyle wStyle = cfg.windStyle;

        float clumpCenterX = bxInt + 0.5f;
        float clumpCenterZ = bzInt + 0.5f;
        float clumpSwayX = colX;
        float clumpSwayZ = colZ;
        float clumpDrop = colDrop;

        for (int i = 0; i < blades; i++) {
            int s = baseSeed + i * 1664525;

            if ((i & 3) == 0) {
                int clumpSeed = baseSeed + (i >> 2) * 97531;
                clumpCenterX = bxInt + 0.15f + fastHashFloat(clumpSeed) * 0.70f;
                clumpCenterZ = bzInt + 0.15f + fastHashFloat(clumpSeed + 54321) * 0.70f;
                clumpSwayX = colX;
                clumpSwayZ = colZ;
                clumpDrop = colDrop;

                if (animateWind) {
                    if (wStyle == DenseGrassConfig.WindStyle.CLUMP_SWIRL) {
                        float warpX = MathHelper.sin(clumpCenterZ * 0.24f * freqScale + time * 0.65f) * 2.2f;
                        float warpZ = MathHelper.cos(clumpCenterX * 0.24f * freqScale - time * 0.58f) * 2.2f;
                        float angleField = (MathHelper.sin((clumpCenterX + warpX) * 0.21f * freqScale + time * 0.95f)
                                          + MathHelper.cos((clumpCenterZ + warpZ) * 0.21f * freqScale - time * 0.82f)) * 1.65f;
                        float gustMag = (0.24f + 0.22f * MathHelper.sin(time * 1.35f + clumpCenterX * 0.16f + clumpCenterZ * 0.14f)) * wStrength;

                        clumpSwayX += (MathHelper.cos(angleField) * 0.75f + windDirX * 0.25f) * gustMag;
                        clumpSwayZ += (MathHelper.sin(angleField) * 0.75f + windDirZ * 0.25f) * gustMag;
                        clumpDrop += gustMag * 0.26f;
                    } else if (wStyle == DenseGrassConfig.WindStyle.DIRECTIONAL_GUSTS) {
                        float wave1 = 0.5f + 0.5f * MathHelper.sin(time * 0.85f - (clumpCenterX * 0.14f + clumpCenterZ * 0.09f) * freqScale);
                        float wave2 = 0.5f + 0.5f * MathHelper.sin(time * 0.55f - (clumpCenterX * 0.07f + clumpCenterZ * 0.05f) * freqScale);
                        float gust = wave1 * 0.65f + wave2 * 0.35f;
                        float lean = (0.42f + gust * 0.24f) * wStrength;
                        clumpSwayX += windDirX * lean;
                        clumpSwayZ += windDirZ * lean;
                        clumpDrop += lean * 0.30f;
                    } else if (wStyle == DenseGrassConfig.WindStyle.GENTLE_BREEZE) {
                        float phase = clumpCenterX * 0.15f * freqScale + clumpCenterZ * 0.10f * freqScale + time * 1.25f;
                        float carpetX = MathHelper.sin(phase) * 0.22f * wStrength;
                        float carpetZ = MathHelper.cos(phase) * 0.11f * wStrength;
                        clumpSwayX += windDirX * 0.06f * wStrength + carpetX;
                        clumpSwayZ += windDirZ * 0.06f * wStrength + carpetZ;
                        clumpDrop += Math.abs(carpetX) * 0.14f;
                    } else {
                        float curveOffset = MathHelper.sin(clumpCenterZ * 0.20f * freqScale + time * 0.42f) * 3.8f
                                          + MathHelper.cos(clumpCenterX * 0.16f * freqScale - time * 0.32f) * 2.4f;
                        float waveFront = 0.5f + 0.5f * MathHelper.sin(time * 1.05f - ((clumpCenterX * 0.18f + clumpCenterZ * 0.13f) * freqScale + curveOffset * 0.25f));
                        float waveCrest = waveFront * waveFront;
                        float lean = (0.14f + waveCrest * 0.50f) * wStrength;
                        clumpSwayX += windDirX * lean;
                        clumpSwayZ += windDirZ * lean + MathHelper.cos(time * 0.85f + clumpCenterX * 0.15f) * 0.05f;
                        clumpDrop += lean * 0.30f;
                    }
                }
            }

            float bx = MathHelper.clamp(clumpCenterX + (fastHashFloat(s) - 0.5f) * 0.28f, bxInt + 0.02f, bxInt + 0.98f);
            float bz = MathHelper.clamp(clumpCenterZ + (fastHashFloat(s + 1013904223) - 0.5f) * 0.28f, bzInt + 0.02f, bzInt + 0.98f);
            float rawHeight = ((1.0f - heightVar * 0.5f) + fastHashFloat(s + 374761393) * heightVar) * heightScale;
            float angle = fastHashFloat(s + 668265263) * 6.2831855f;

            float dirX = MathHelper.cos(angle);
            float dirZ = MathHelper.sin(angle);

            float naturalTilt = (spread * 0.72f + fastHashFloat(s + 91234567) * spread * 0.65f) * rawHeight;
            float heightSq = rawHeight * rawHeight;

            float microX = 0.0f;
            float microZ = 0.0f;
            if (animateWind) {
                float tipPhase1 = time * 3.4f + i * 2.399f + bx * 1.7f;
                float tipPhase2 = time * 4.7f - i * 1.618f + bz * 1.9f;
                microX = (MathHelper.sin(tipPhase1) * 0.055f + MathHelper.cos(tipPhase2) * 0.025f) * wStrength;
                microZ = (MathHelper.cos(tipPhase1) * 0.045f - MathHelper.sin(tipPhase2) * 0.025f) * wStrength;
            }

            float swayX = dirX * naturalTilt + (clumpSwayX + microX) * heightSq;
            float swayZ = dirZ * naturalTilt + (clumpSwayZ + microZ) * heightSq;
            float bendDrop = naturalTilt * 0.24f + clumpDrop * heightSq;

            float tipY = by + Math.max(0.10f, rawHeight - bendDrop);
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
