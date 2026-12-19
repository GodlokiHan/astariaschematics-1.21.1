package com.dvine.astariaschematics.render;

import com.dvine.astariaschematics.astariaschematics;
import com.dvine.astariaschematics.selection.SelectionManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = astariaschematics.MODID, value = Dist.CLIENT)
public final class SelectionRenderer {
    private SelectionRenderer() {}

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }

        AABB selectionBox = SelectionManager.getSelectionBox();
        if (selectionBox == null) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        Vec3 cameraPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer lineConsumer = bufferSource.getBuffer(RenderType.lines());

        poseStack.pushPose();
        poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

        // Overall bounding box in cyan (inflated slightly by 0.002 to prevent z-fighting)
        LevelRenderer.renderLineBox(
            poseStack,
            lineConsumer,
            selectionBox.inflate(0.002),
            0.1f, 0.9f, 1.0f, 1.0f
        );

        // Highlight Pos1 corner in bright blue
        BlockPos p1 = SelectionManager.getPos1();
        if (p1 != null) {
            LevelRenderer.renderLineBox(
                poseStack,
                lineConsumer,
                new AABB(p1).inflate(0.004),
                0.2f, 0.4f, 1.0f, 1.0f
            );
        }

        // Highlight Pos2 corner in orange
        BlockPos p2 = SelectionManager.getPos2();
        if (p2 != null) {
            LevelRenderer.renderLineBox(
                poseStack,
                lineConsumer,
                new AABB(p2).inflate(0.004),
                1.0f, 0.5f, 0.1f, 1.0f
            );
        }

        poseStack.popPose();
        bufferSource.endBatch(RenderType.lines());
    }
}
