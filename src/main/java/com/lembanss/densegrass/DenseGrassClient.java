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
import java.util.*;

public class DenseGrassClient implements ClientModInitializer {
    private static final Map<Long, Integer> BIOME_COLOR_CACHE = new HashMap<>(512);
    private static final Map<Long, Boolean> SNOW_BIOME_CACHE = new HashMap<>(512);
    private static final Map<Long, long[]> FOOTSTEP_TRAILS = new HashMap<>(512);
    private static final List<float[]> BLADE_PARTICLES = new ArrayList<>(128);
    private static long lastCacheClearTick = 0;
    private static long lastParticleTick = 0;

    @Override
    public void onInitializeClient() {
        DenseGrassConfig.load();

        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            if (!DenseGrassConfig.INSTANCE.enabled) return;
            MinecraftClient client = MinecraftClient.getInstance();
            World world = client.world;
            Entity camEntity = client.getCameraEntity();
            if (world == null || camEntity == null) return;

            long worldTime = world.getTime();
            if (worldTime - lastCacheClearTick > 300) {
                BIOME_COLOR_CACHE.clear();
                SNOW_BIOME_CACHE.clear();
                lastCacheClearTick = worldTime;
            }

            long recoveryTicks = Math.max(100L, (long) (MathHelper.clamp(DenseGrassConfig.INSTANCE.trailRecoveryPct * 0.1f, 3.0f, 25.0f) * 20.0f));
            if (!FOOTSTEP_TRAILS.isEmpty() && (worldTime & 7) == 0) {
                FOOTSTEP_TRAILS.entrySet().removeIf(e -> worldTime - e.getValue()[0] > recoveryTicks);
            }

            float weatherMult = world.isThundering() ? 2.15f : (world.isRaining() ? 1.60f : 1.0f);
            Vec3d camPos = context.camera().getPos();
            float yawRad = context.camera().getYaw() * 0.017453292F;
            double lookX = -MathHelper.sin(yawRad), lookZ = MathHelper.cos(yawRad);

            MatrixStack matrices = context.matrixStack();
            if (matrices == null) return;

            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);

            BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
            Matrix4f matrix = matrices.peek().getPositionMatrix();

            BlockPos center = camEntity.getBlockPos();
            int renderRadius = MathHelper.clamp(DenseGrassConfig.INSTANCE.renderChunks, 1, 32) * 16;
            int renderRadiusSq = renderRadius * renderRadius;
            float tickDelta = context.tickCounter().getTickDelta(true);
            float windSpeed = Math.max(0.95f, DenseGrassConfig.INSTANCE.windSpeedPct * 0.01f);
            float time = (worldTime + tickDelta) * 0.075f * windSpeed * (weatherMult > 1.0f ? 1.25f : 1.0f);

            List<Entity> entities = DenseGrassConfig.INSTANCE.entityPhysics ?
                    world.getOtherEntities(null, camEntity.getBoundingBox().expand(Math.min(renderRadius, 32))) : List.of();
            if (DenseGrassConfig.INSTANCE.entityPhysics && !entities.contains(camEntity)) {
                entities = new ArrayList<>(entities);
                entities.add(camEntity);
            }

            for (Entity e : entities) {
                double vx = e.getX() - e.prevX, vz = e.getZ() - e.prevZ;
                double speedSq = vx * vx + vz * vz;
                int ex = MathHelper.floor(e.getX()), ey = MathHelper.floor(e.getY() - 0.2), ez = MathHelper.floor(e.getZ());
                for (int ox = -1; ox <= 1; ox++) {
                    for (int oz = -1; oz <= 1; oz++) {
                        BlockPos bp = new BlockPos(ex + ox, ey, ez + oz);
                        if (!isGrassyGround(world.getBlockState(bp))) continue;
                        double dx = (bp.getX() + 0.5) - e.getX();
                        double dz = (bp.getZ() + 0.5) - e.getZ();
                        double dSq = dx * dx + dz * dz;
                        if (dSq < 2.10 && dSq > 0.0001) {
                            float inv = 1.0f / (float) Math.sqrt(dSq);
                            float force = (1.45f - (1.0f / inv)) * Math.max(1.15f, DenseGrassConfig.INSTANCE.pushForcePct * 0.01f);
                            float px = (float) dx * inv * force;
                            float pz = (float) dz * inv * force;
                            long key = bp.asLong();
                            long[] prev = FOOTSTEP_TRAILS.get(key);
                            boolean fresh = prev == null || (worldTime - prev[0] > 18);
                            FOOTSTEP_TRAILS.put(key, new long[]{worldTime, Float.floatToIntBits(px * 1.25f), Float.floatToIntBits(pz * 1.25f)});

                            if (fresh && DenseGrassConfig.INSTANCE.enableParticles && (worldTime - lastParticleTick >= 2) && speedSq > 0.0004) {
                                int col = getCachedGrassColor(world, bp);
                                float r = MathHelper.clamp(((col >> 16) & 0xFF) / 255f, 0.15f, 0.85f);
                                float g = MathHelper.clamp(((col >> 8) & 0xFF) / 255f, 0.30f, 0.95f);
                                float b = MathHelper.clamp((col & 0xFF) / 255f, 0.10f, 0.65f);
                                int count = Math.max(3, DenseGrassConfig.INSTANCE.particleBurstCount);
                                for (int p = 0; p < count && BLADE_PARTICLES.size() < 120; p++) {
                                    float ang = world.random.nextFloat() * 6.2831855f;
                                    float spd = 0.03f + world.random.nextFloat() * 0.05f;
                                    BLADE_PARTICLES.add(new float[]{
                                        (float) e.getX() + (world.random.nextFloat() - 0.5f) * 0.6f,
                                        (float) e.getY() + 0.25f + world.random.nextFloat() * 0.35f,
                                        (float) e.getZ() + (world.random.nextFloat() - 0.5f) * 0.6f,
                                        MathHelper.cos(ang) * spd + px * 0.04f,
                                        0.045f + world.random.nextFloat() * 0.045f,
                                        MathHelper.sin(ang) * spd + pz * 0.04f,
                                        ang, r, g, b, 28f + world.random.nextFloat() * 14f
                                    });
                                }
                                lastParticleTick = worldTime;
                            }
                        }
                    }
                }
            }

            float windRad = DenseGrassConfig.INSTANCE.windDirection * 0.017453292F;
            float windDirX = MathHelper.cos(windRad), windDirZ = MathHelper.sin(windRad);

            BlockPos.Mutable pos = new BlockPos.Mutable();
            for (int x = -renderRadius; x <= renderRadius; x++) {
                int xSq = x * x;
                for (int z = -renderRadius; z <= renderRadius; z++) {
                    int distSq = xSq + z * z;
                    if (distSq > renderRadiusSq) continue;
                    if (distSq > 36 && (x * lookX + z * lookZ) < -Math.sqrt(distSq) * 0.30) continue;

                    int wx = center.getX() + x, wz = center.getZ() + z;
                    for (int y = -32; y <= 32; y++) {
                        int wy = center.getY() + y;
                        pos.set(wx, wy, wz);
                        if (isGrassyGround(world.getBlockState(pos))) {
                            pos.setY(wy + 1);
                            BlockState above = world.getBlockState(pos);
                            if (above.isAir() || isVanillaGrassPlant(above)) {
                                pos.setY(wy);
                                double camDistSq = (wx + 0.5 - camPos.x) * (wx + 0.5 - camPos.x) + (wy + 1.0 - camPos.y) * (wy + 1.0 - camPos.y) + (wz + 0.5 - camPos.z) * (wz + 0.5 - camPos.z);
                                renderBlockGrass(matrix, buffer, world, pos, worldTime, recoveryTicks, time, weatherMult, windDirX, windDirZ, entities, (int) camDistSq);
                            }
                        }
                    }
                }
            }

            Iterator<float[]> pit = BLADE_PARTICLES.iterator();
            while (pit.hasNext()) {
                float[] pt = pit.next();
                pt[0] += pt[3] + windDirX * 0.008f;
                pt[1] += pt[4];
                pt[2] += pt[5] + windDirZ * 0.008f;
                pt[4] -= 0.0038f;
                pt[3] *= 0.96f;
                pt[5] *= 0.96f;
                pt[6] += 0.22f;
                pt[10] -= 1.0f;
                if (pt[10] <= 0) { pit.remove(); continue; }

                float ca = MathHelper.cos(pt[6]) * 0.045f, sa = MathHelper.sin(pt[6]) * 0.045f;
                float tx = pt[0] + sa * 1.6f, ty = pt[1] + 0.14f, tz = pt[2] - ca * 1.6f;

                buffer.vertex(matrix, pt[0] - ca, pt[1], pt[2] - sa).color(pt[7] * 0.7f, pt[8] * 0.75f, pt[9] * 0.7f, 1.0f);
                buffer.vertex(matrix, pt[0] + ca, pt[1], pt[2] + sa).color(pt[7] * 0.7f, pt[8] * 0.75f, pt[9] * 0.7f, 1.0f);
                buffer.vertex(matrix, tx, ty, tz).color(Math.min(1f, pt[7] * 1.2f), Math.min(1f, pt[8] * 1.2f), Math.min(1f, pt[9] * 1.15f), 1.0f);
            }

            BuiltBuffer built = buffer.endNullable();
            if (built != null) BufferRenderer.drawWithGlobalProgram(built);

            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            matrices.pop();
        });
    }

    private static boolean isGrassyGround(BlockState state) {
        if (state.isOf(Blocks.GRASS_BLOCK) || state.isOf(Blocks.MOSS_BLOCK) || state.isOf(Blocks.PODZOL) || state.isOf(Blocks.MYCELIUM)) return true;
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
        seed ^= seed << 13; seed ^= seed >>> 17; seed ^= seed << 5;
        return (seed & 0x7FFFFFFF) * 4.6566129E-10f;
    }

    private void renderBlockGrass(Matrix4f matrix, BufferBuilder buffer, World world, BlockPos pos, long worldTime, long recoveryTicks, float time, float weatherMult, float windDirX, float windDirZ, List<Entity> entities, int distSq) {
        DenseGrassConfig cfg = DenseGrassConfig.INSTANCE;
        int bxInt = pos.getX(), byInt = pos.getY(), bzInt = pos.getZ();
        int baseSeed = (bxInt * 73856093) ^ (byInt * 19349663) ^ (bzInt * 83492791);

        int baseColor = getCachedGrassColor(world, pos);
        float shade = cfg.grassBrightnessPct * 0.01f;
        float rBase = MathHelper.clamp((((baseColor >> 16) & 0xFF) * 0.003921569f) * shade, 0.10f, 0.72f);
        float gBase = MathHelper.clamp((((baseColor >> 8) & 0xFF) * 0.003921569f) * shade, 0.22f, 0.92f);
        float bBase = MathHelper.clamp(((baseColor & 0xFF) * 0.003921569f) * shade, 0.06f, 0.55f);

        GrassStyle style = cfg.grassStyle;
        int blades = Math.max(1, cfg.grassDensity);
        if (style == GrassStyle.WILD_MEADOW || style == GrassStyle.RIBBON_FUR || style == GrassStyle.PRISMATIC_3D) blades = Math.max(1, (int) (blades * 0.70f));

        float lodWidthMult = 1.0f;
        if (distSq > 2304) { blades = Math.max(4, blades >> 2); lodWidthMult = 2.25f; }
        else if (distSq > 400) { blades = Math.max(6, blades >> 1); lodWidthMult = 1.65f; }

        float baseWidth = (style == GrassStyle.RIBBON_FUR || style == GrassStyle.PRISMATIC_3D ? 0.072f : 0.052f) * (cfg.grassThicknessPct * 0.01f) * lodWidthMult;
        float heightScale = cfg.grassHeightPct * 0.01f;
        float heightVar = MathHelper.clamp(cfg.heightVariationPct * 0.01f, 0.0f, 1.0f);
        float spread = MathHelper.clamp(cfg.spreadAnglePct * 0.01f, 0.0f, 1.0f);

        float shadow = MathHelper.clamp(cfg.rootShadowPct * 0.01f, 0.2f, 1.0f);
        float rBot = rBase * shadow, gBot = gBase * (shadow + 0.05f), bBot = bBase * shadow;
        float rTopBase = Math.min(1f, rBase * 1.12f), gTopBase = Math.min(1f, gBase * 1.16f), bTopBase = Math.min(1f, bBase * 1.08f);

        if (cfg.snowyFrostTips && isSnowyBiome(pos)) {
            float frost = world.isRaining() ? 0.68f : 0.45f;
            rTopBase = MathHelper.lerp(frost, rTopBase, 0.94f);
            gTopBase = MathHelper.lerp(frost, gTopBase, 0.96f);
            bTopBase = MathHelper.lerp(frost, bTopBase, 1.00f);
        }

        float by = byInt + 1.0f;
        float colX = 0.0f, colZ = 0.0f, colDrop = 0.0f;
        float pushPower = Math.max(1.15f, cfg.pushForcePct * 0.01f);

        if (distSq <= 1024) {
            float bcX = bxInt + 0.5f, bcZ = bzInt + 0.5f;
            for (Entity e : entities) {
                double dx = bcX - e.getX(), dz = bcZ - e.getZ(), dy = Math.abs(by - e.getY());
                double eDistSq = dx * dx + dz * dz;
                if (dy < 1.6 && eDistSq < 2.25 && eDistSq > 0.0005) {
                    float inv = 1.0f / (float) Math.sqrt(eDistSq);
                    float push = (1.50f - (1.0f / inv)) * pushPower;
                    colX += (float) dx * inv * push;
                    colZ += (float) dz * inv * push;
                    colDrop += push * 0.50f;
                }
            }
        }

        long[] trail = FOOTSTEP_TRAILS.get(pos.asLong());
        if (trail != null) {
            long elapsed = worldTime - trail[0];
            if (elapsed < recoveryTicks) {
                float progress = (float) elapsed / (float) recoveryTicks;
                float fade = 1.0f - (progress * progress * (3.0f - 2.0f * progress));
                float tpx = Float.intBitsToFloat((int) trail[1]) * fade;
                float tpz = Float.intBitsToFloat((int) trail[2]) * fade;
                if (Math.abs(tpx) > Math.abs(colX)) colX = tpx;
                if (Math.abs(tpz) > Math.abs(colZ)) colZ = tpz;
                colDrop = Math.max(colDrop, (Math.abs(tpx) + Math.abs(tpz)) * 0.52f);
            }
        }

        float freqScale = 1.0f / Math.max(0.25f, cfg.waveScalePct * 0.01f);
        float wStrength = Math.max(0.85f, cfg.windStrengthPct * 0.01f) * weatherMult;
        float colorVar = MathHelper.clamp(cfg.colorVariationPct * 0.01f, 0.0f, 0.6f);

        float clumpCenterX = bxInt + 0.5f, clumpCenterZ = bzInt + 0.5f;
        float clumpSwayX = colX, clumpSwayZ = colZ, clumpDrop = colDrop;
        float rTip = rTopBase, gTip = gTopBase, bTip = bTopBase;

        for (int i = 0; i < blades; i++) {
            int s = baseSeed + i * 1664525;
            if ((i & 3) == 0) {
                int clumpSeed = baseSeed + (i >> 2) * 97531;
                clumpCenterX = bxInt + 0.15f + fastHashFloat(clumpSeed) * 0.70f;
                clumpCenterZ = bzInt + 0.15f + fastHashFloat(clumpSeed + 54321) * 0.70f;

                float waveFront = 0.5f + 0.5f * MathHelper.sin(time * 1.15f - (clumpCenterX * 0.18f + clumpCenterZ * 0.13f) * freqScale);
                float lean = (0.18f + waveFront * waveFront * 0.52f) * wStrength;
                clumpSwayX = colX + windDirX * lean;
                clumpSwayZ = colZ + windDirZ * lean + MathHelper.cos(time * 0.95f + clumpCenterX * 0.15f) * 0.08f;
                clumpDrop = colDrop + lean * 0.28f;

                float tintShift = 1.0f + (fastHashFloat(clumpSeed + 77777) - 0.5f) * 2.0f * colorVar;
                rTip = MathHelper.clamp(rTopBase * tintShift, 0.0f, 1.0f);
                gTip = MathHelper.clamp(gTopBase * tintShift, 0.0f, 1.0f);
                bTip = MathHelper.clamp(bTopBase * tintShift, 0.0f, 1.0f);
            }

            float bx = MathHelper.clamp(clumpCenterX + (fastHashFloat(s) - 0.5f) * 0.28f, bxInt + 0.02f, bxInt + 0.98f);
            float bz = MathHelper.clamp(clumpCenterZ + (fastHashFloat(s + 1013904223) - 0.5f) * 0.28f, bzInt + 0.02f, bzInt + 0.98f);
            float rawHeight = ((1.0f - heightVar * 0.5f) + fastHashFloat(s + 374761393) * heightVar) * heightScale;
            float angle = fastHashFloat(s + 668265263) * 6.2831855f;
            float dirX = MathHelper.cos(angle), dirZ = MathHelper.sin(angle);

            float naturalTilt = (spread * 0.72f + fastHashFloat(s + 91234567) * spread * 0.65f) * rawHeight;
            float heightSq = rawHeight * rawHeight;
            float microX = MathHelper.sin(time * 3.4f + i * 2.399f + bx * 1.7f) * 0.065f * wStrength;
            float microZ = MathHelper.cos(time * 3.4f + i * 2.399f + bz * 1.9f) * 0.055f * wStrength;

            float swayX = dirX * naturalTilt + (clumpSwayX + microX) * heightSq;
            float swayZ = dirZ * naturalTilt + (clumpSwayZ + microZ) * heightSq;
            float tipY = by + Math.max(0.06f, rawHeight - (naturalTilt * 0.24f + clumpDrop * heightSq));
            float dx = dirX * baseWidth, dz = dirZ * baseWidth;

            if (style == GrassStyle.RIBBON_FUR) {
                float tipDx = dx * 0.35f, tipDz = dz * 0.35f;
                buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + dx, by, bz + dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + swayX + tipDx, tipY, bz + swayZ + tipDz).color(rTip, gTip, bTip, 1.0f);
                buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + swayX + tipDx, tipY, bz + swayZ + tipDz).color(rTip, gTip, bTip, 1.0f);
                buffer.vertex(matrix, bx + swayX - tipDx, tipY, bz + swayZ - tipDz).color(rTip, gTip, bTip, 1.0f);
            } else {
                buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + dx, by, bz + dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + swayX, tipY, bz + swayZ).color(rTip, gTip, bTip, 1.0f);
            }
        }
    }
}
