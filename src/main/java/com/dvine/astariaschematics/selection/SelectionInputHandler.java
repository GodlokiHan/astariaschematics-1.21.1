package com.dvine.astariaschematics.selection;

import com.dvine.astariaschematics.astariaschematics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = astariaschematics.MODID, value = Dist.CLIENT)
public final class SelectionInputHandler {
    private SelectionInputHandler() {}

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (!event.getLevel().isClientSide()) return;

        Player player = event.getEntity();
        if (player.getMainHandItem().is(Items.STICK)) {
            BlockPos pos = event.getPos();
            SelectionManager.setPos1(pos);
            player.displayClientMessage(
                Component.literal("§b[Astaria] Pos1 set: " + pos.toShortString()),
                true
            );
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().isClientSide() || event.getHand() != InteractionHand.MAIN_HAND) return;

        Player player = event.getEntity();
        if (player.getMainHandItem().is(Items.STICK)) {
            BlockPos pos = event.getPos();
            SelectionManager.setPos2(pos);
            player.displayClientMessage(
                Component.literal("§6[Astaria] Pos2 set: " + pos.toShortString()),
                true
            );
            event.setCanceled(true);
        }
    }
}
