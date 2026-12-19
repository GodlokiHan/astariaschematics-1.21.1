package com.dvine.astariaschematics.render;

import com.dvine.astariaschematics.astariaschematics;
import com.dvine.astariaschematics.schematic.SchematicData;
import com.dvine.astariaschematics.schematic.SchematicManager;
import com.dvine.astariaschematics.schematic.SchematicVerifier;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = astariaschematics.MODID, value = Dist.CLIENT)
public final class SchematicRenderer {
    @Nullable
    private static VertexBuffer cachedBuffer = null;
    @Nullable
    private static SchematicData cachedSchematic = null;
    private static boolean dirty = true;

    private SchematicRenderer() {}

    public static void markDirty() {
        dirty = true;
    }

    private static void rebuildMesh(SchematicData schematic) {
        if (cachedBuffer != null) {
            cachedBuffer.close();
            cachedBuffer = null;
        }

        Minecraft mc = Minecraft.getInstance();
        BlockRenderDispatcher dispatcher = mc.getBlockRenderer();
        SchematicBlockView view = new SchematicBlockView(schematic, mc.level);
        ByteBufferBuilder byteBuilder = new ByteBufferBuilder(1024 * 1024);
        BufferBuilder builder = new BufferBuilder(byteBuilder, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);

        PoseStack poseStack = new PoseStack();
        BlockPos.MutableBlockPos localPos = new BlockPos.MutableBlockPos();
        RandomSource random = RandomSource.create();

        for (int y = 0; y < schematic.getHeight(); y++) {
            for (int z = 0; z < schematic.getLength(); z++) {
                for (int x = 0; x < schematic.getWidth(); x++) {
                    BlockState state = schematic.getBlockState(x, y, z);
                    if (state.isAir() || state.is(Blocks.VOID_AIR) || state.is(Blocks.CAVE_AIR)) {
                        continue;
                    }
                    if (state.getRenderShape() != RenderShape.MODEL) {
                        continue;
                    }

                    localPos.set(x, y, z);
                    poseStack.pushPose();
                    poseStack.translate(x, y, z);

                    random.setSeed(state.getSeed(localPos));
                    dispatcher.renderBatched(
                        state,
                        localPos,
                        view,
                        poseStack,
                        builder,
                        true,
                        random
                    );

                    poseStack.popPose();
                }
            }
        }

        MeshData meshData = builder.build();
        if (meshData != null) {
            cachedBuffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
            cachedBuffer.bind();
            cachedBuffer.upload(meshData);
            VertexBuffer.unbind();
        }

        byteBuilder.close();
        cachedSchematic = schematic;
        dirty = false;
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }

        SchematicData schematic = SchematicManager.getActiveSchematic();
        BlockPos origin = SchematicManager.getPlacementOrigin();
        if (schematic == null || origin == null) {
            return;
        }

        if (dirty || cachedSchematic != schematic) {
            rebuildMesh(schematic);
        }

        Minecraft mc = Minecraft.getInstance();
        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();

        // Draw placement bounding box + verification highlights
        MultiBufferSource.BufferSource lineSource = mc.renderBuffers().bufferSource();
        VertexConsumer lines = lineSource.getBuffer(RenderType.lines());

        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        AABB box = new AABB(
            origin.getX(),
            origin.getY(),
            origin.getZ(),
            origin.getX() + schematic.getWidth(),
            origin.getY() + schematic.getHeight(),
            origin.getZ() + schematic.getLength()
        );
        LevelRenderer.renderLineBox(poseStack, lines, box.inflate(0.003), 0.2f, 1.0f, 0.5f, 1.0f);

        if (SchematicVerifier.isEnabled()) {
            for (BlockPos pos : SchematicVerifier.getMissingPositions()) {
                LevelRenderer.renderLineBox(poseStack, lines, new AABB(pos).inflate(0.005), 1.0f, 0.75f, 0.1f, 1.0f);
            }
            for (BlockPos pos : SchematicVerifier.getMismatchPositions()) {
                LevelRenderer.renderLineBox(poseStack, lines, new AABB(pos).inflate(0.007), 1.0f, 0.15f, 0.2f, 1.0f);
            }
        }

        poseStack.popPose();
        lineSource.endBatch(RenderType.lines());

        if (cachedBuffer == null) {
            return;
        }

        // Draw cached schematic mesh at placement origin with semi-transparent tint
        poseStack.pushPose();
        poseStack.translate(origin.getX() - cam.x, origin.getY() - cam.y, origin.getZ() - cam.z);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 0.65f);

        Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(poseStack.last().pose());
        cachedBuffer.bind();
        cachedBuffer.drawWithShader(modelView, event.getProjectionMatrix(), GameRenderer.getRendertypeCutoutShader());
        VertexBuffer.unbind();

        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.disableBlend();
        poseStack.popPose();
    }
}
