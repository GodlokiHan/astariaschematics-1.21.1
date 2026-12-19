package com.dvine.astariaschematics.selection;

import com.dvine.astariaschematics.astariaschematics;
import com.dvine.astariaschematics.schematic.SchematicManager;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;

@EventBusSubscriber(modid = astariaschematics.MODID, value = Dist.CLIENT)
public final class PlacementInputHandler {
    private PlacementInputHandler() {}

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null) {
            return;
        }
        if (!mc.player.getMainHandItem().is(Items.STICK)) {
            return;
        }
        if (SchematicManager.getActiveSchematic() == null || SchematicManager.getPlacementOrigin() == null) {
            return;
        }

        double deltaY = event.getScrollDeltaY();
        if (deltaY == 0.0) {
            return;
        }

        int step = deltaY > 0 ? 1 : -1;
        if (mc.player.isShiftKeyDown()) {
            SchematicManager.moveOriginBy(0, step, 0);
        } else {
            Direction facing = mc.player.getDirection();
            SchematicManager.moveOriginBy(
                facing.getStepX() * step,
                0,
                facing.getStepZ() * step
            );
        }

        BlockPos updated = SchematicManager.getPlacementOrigin();
        if (updated != null) {
            mc.player.displayClientMessage(
                Component.literal("§a[Astaria] Origin: " + updated.toShortString()),
                true
            );
        }
        event.setCanceled(true);
    }
}
