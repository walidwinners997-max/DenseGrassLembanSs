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
import java.util.Random;

public class DenseGrassClient implements ClientModInitializer {
    private static final Map<Long, Integer> BIOME_COLOR_CACHE = new HashMap<>();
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

            if (world.getTime() - lastCacheClearTick > 200) {
                BIOME_COLOR_CACHE.clear();
                lastCacheClearTick = world.getTime();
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
            float time = (world.getTime() + tickDelta) * 0.05f * DenseGrassConfig.INSTANCE.windSpeed;
            List<Entity> nearbyEntities = DenseGrassConfig.INSTANCE.entityPhysics ?
                    world.getOtherEntities(null, cameraEntity.getBoundingBox().expand(Math.min(renderRadius, 32))) : List.of();

            BlockPos.Mutable pos = new BlockPos.Mutable();
            for (int x = -renderRadius; x <= renderRadius; x++) {
                for (int z = -renderRadius; z <= renderRadius; z++) {
                    int distSq = x * x + z * z;
                    if (distSq > renderRadiusSq) continue;

                    if (distSq > 36) {
                        double dot = x * lookX + z * lookZ;
                        if (dot < -Math.sqrt(distSq) * 0.35) continue;
                    }

                    boolean animateWind = distSq <= windRadiusSq;

                    for (int y = -32; y <= 32; y++) {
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

    private int getCachedGrassColor(World world, BlockPos pos) {
        long key = (((long) (pos.getX() >> 2)) << 32) ^ ((pos.getZ() >> 2) & 0xFFFFFFFFL);
        Integer cached = BIOME_COLOR_CACHE.get(key);
        if (cached != null) return cached;
        int color = world.getBiome(pos).value().getGrassColorAt(pos.getX(), pos.getZ());
        BIOME_COLOR_CACHE.put(key, color);
        return color;
    }

    private void renderBlockGrass(Matrix4f matrix, BufferBuilder buffer, World world, BlockPos pos, float time, List<Entity> entities, int distSq, boolean animateWind) {
        long seed = MathHelper.hashCode(pos.getX(), pos.getY(), pos.getZ());
        Random rand = new Random(seed);
        int baseColor = getCachedGrassColor(world, pos);

        float shade = DenseGrassConfig.INSTANCE.grassBrightness;
        float rBase = MathHelper.clamp((((baseColor >> 16) & 0xFF) / 255.0f) * shade, 0.12f, 0.55f);
        float gBase = MathHelper.clamp((((baseColor >> 8) & 0xFF) / 255.0f) * shade, 0.28f, 0.78f);
        float bBase = MathHelper.clamp(((baseColor & 0xFF) / 255.0f) * shade, 0.08f, 0.42f);

        GrassStyle style = DenseGrassConfig.INSTANCE.grassStyle;
        int blades = DenseGrassConfig.INSTANCE.grassDensity;
        if (style == GrassStyle.WILD_MEADOW || style == GrassStyle.RIBBON_FUR) {
            blades = Math.max(1, (int)(blades * 0.65f));
        }
        if (distSq > 2304) {
            blades = Math.max(2, blades / 4);
        } else if (distSq > 576) {
            blades = Math.max(3, blades / 2);
        }

        float baseWidth = (style == GrassStyle.RIBBON_FUR ? 0.085f : 0.055f) * DenseGrassConfig.INSTANCE.grassThickness;
        float heightScale = DenseGrassConfig.INSTANCE.grassHeight;

        float rBot = rBase * 0.65f, gBot = gBase * 0.70f, bBot = bBase * 0.65f;
        float rTop = Math.min(1f, rBase * 1.08f), gTop = Math.min(1f, gBase * 1.12f), bTop = Math.min(1f, bBase * 1.06f);

        for (int i = 0; i < blades; i++) {
            float bx = pos.getX() + rand.nextFloat();
            float by = pos.getY() + 1.0f;
            float bz = pos.getZ() + rand.nextFloat();

            float height = (0.55f + rand.nextFloat() * 0.45f) * heightScale;
            float angle = rand.nextFloat() * (float) Math.PI * 2.0f;

            float swayX = 0.0f;
            float swayZ = 0.0f;

            if (animateWind) {
                swayX = MathHelper.sin(time + bx * 0.35f + bz * 0.25f) * 0.28f;
                swayZ = MathHelper.cos(time * 0.8f + bz * 0.3f) * 0.18f;
            }

            if (distSq <= 1024) {
                for (Entity e : entities) {
                    double dx = bx - e.getX();
                    double dz = bz - e.getZ();
                    double dy = Math.abs(by - e.getY());
                    double eDistSq = dx * dx + dz * dz;
                    if (dy < 1.5 && eDistSq < 1.44 && eDistSq > 0.001) {
                        float push = (1.2f - (float) Math.sqrt(eDistSq)) * 0.65f;
                        swayX += (float) (dx / Math.sqrt(eDistSq)) * push;
                        swayZ += (float) (dz / Math.sqrt(eDistSq)) * push;
                    }
                }
            }

            float dx = MathHelper.cos(angle) * baseWidth;
            float dz = MathHelper.sin(angle) * baseWidth;

            if (style == GrassStyle.RIBBON_FUR) {
                float curlX = -dz * 1.8f + swayX;
                float curlZ = dx * 1.8f + swayZ;
                float tipDx = dx * 0.45f;
                float tipDz = dz * 0.45f;

                buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + dx, by, bz + dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + curlX + tipDx, by + height, bz + curlZ + tipDz).color(rTop, gTop, bTop, 1.0f);

                buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + curlX + tipDx, by + height, bz + curlZ + tipDz).color(rTop, gTop, bTop, 1.0f);
                buffer.vertex(matrix, bx + curlX - tipDx, by + height, bz + curlZ - tipDz).color(rTop, gTop, bTop, 1.0f);
            } else if (style == GrassStyle.WILD_MEADOW) {
                float lean = 0.14f;
                buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + dx, by, bz + dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx - dz * 2.2f + swayX - lean, by + height, bz + dx * 2.2f + swayZ).color(rTop, gTop, bTop, 1.0f);

                buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBot, gBot, bBot, 1.0f);
                buffer.vertex(matrix, bx + dx, by, bz + dz).color(rBot, gBot, bBot, 1.0f);
buffer.vertex(matrix, bx + dz * 2.2f + swayX + lean, by + height * 0.88f, bz - dx * 2.2f + swayZ).color(rTop, gTop, bTop, 1.0f);
} else {
buffer.vertex(matrix, bx - dx, by, bz - dz).color(rBot, gBot, bBot, 1.0f);
buffer.vertex(matrix, bx + dx, by, bz + dz).color(rBot, gBot, bBot, 1.0f);
buffer.vertex(matrix, bx + swayX, by + height, bz + swayZ).color(rTop, gTop, bTop, 1.0f);
}
}
}
}
