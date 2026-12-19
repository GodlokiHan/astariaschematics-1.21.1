package com.dvine.astariaschematics.selection;

import com.dvine.astariaschematics.astariaschematics;
import com.dvine.astariaschematics.schematic.SchematicData;
import com.dvine.astariaschematics.schematic.SchematicManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = astariaschematics.MODID, value = Dist.CLIENT)
public final class EasyPlaceHandler {
    private static boolean enabled = false;
    private static boolean placing = false;

    private EasyPlaceHandler() {}

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static boolean toggle() {
        enabled = !enabled;
        return enabled;
    }

    @Nullable
    private static BlockState getExpectedStateAtWorldPos(SchematicData schematic, BlockPos origin, BlockPos worldPos) {
        int lx = worldPos.getX() - origin.getX();
        int ly = worldPos.getY() - origin.getY();
        int lz = worldPos.getZ() - origin.getZ();

        if (lx < 0 || lx >= schematic.getWidth()
            || ly < 0 || ly >= schematic.getHeight()
            || lz < 0 || lz >= schematic.getLength()) {
            return null;
        }
        return schematic.getBlockState(lx, ly, lz);
    }

    private static boolean isInsideSchematic(SchematicData schematic, BlockPos origin, BlockPos worldPos) {
        return getExpectedStateAtWorldPos(schematic, origin, worldPos) != null;
    }

    @Nullable
    private static BlockPos resolveTargetSchematicPos(
        Minecraft mc,
        Level level,
        SchematicData schematic,
        BlockPos origin,
        BlockPos clickedPos,
        Direction clickedFace
    ) {
        BlockState clickedState = level.getBlockState(clickedPos);

        // If the clicked block itself is inside the schematic and unsatisfied, target it directly
        BlockState expectedAtClicked = getExpectedStateAtWorldPos(schematic, origin, clickedPos);
        if (expectedAtClicked != null && !expectedAtClicked.isAir() && !clickedState.equals(expectedAtClicked)) {
            if (clickedState.canBeReplaced()) {
                return clickedPos.immutable();
            }
        }

        // Otherwise, placing against clickedFace targets the adjacent block position
        BlockPos adjacentPos = clickedPos.relative(clickedFace);
        BlockState expectedAtAdjacent = getExpectedStateAtWorldPos(schematic, origin, adjacentPos);
        if (expectedAtAdjacent != null && !expectedAtAdjacent.isAir()) {
            BlockState actualAtAdjacent = level.getBlockState(adjacentPos);
            if (!actualAtAdjacent.equals(expectedAtAdjacent)) {
                return adjacentPos.immutable();
            }
        }

        return null;
    }

    private static boolean selectOrProvisionItem(Player player, MultiPlayerGameMode gameMode, Item wantedItem) {
        if (wantedItem == Items.AIR) {
            return false;
        }

        Inventory inv = player.getInventory();
        if (inv.getSelected().is(wantedItem)) {
            return true;
        }

        // 1. Check hotbar (0..8)
        for (int slot = 0; slot < 9; slot++) {
            if (inv.getItem(slot).is(wantedItem)) {
                inv.selected = slot;
                return true;
            }
        }

        // 2. Check main inventory (9..35) and swap into active hotbar slot
        for (int slot = 9; slot < 36; slot++) {
            if (inv.getItem(slot).is(wantedItem)) {
                int targetHotbar = inv.selected;
                ItemStack currentHotbarStack = inv.getItem(targetHotbar);
                ItemStack matchingStack = inv.getItem(slot);
                inv.setItem(targetHotbar, matchingStack);
                inv.setItem(slot, currentHotbarStack);
                return true;
            }
        }

        // 3. Creative mode: pull stack directly from creative inventory into active hotbar slot
        if (player.getAbilities().instabuild) {
            int hotbarSlot = inv.selected;
            ItemStack creativeStack = new ItemStack(wantedItem, wantedItem.getDefaultMaxStackSize());
            inv.setItem(hotbarSlot, creativeStack);
            // Hotbar slot index in creative packet is 36 + hotbarSlot (0..8 -> 36..44)
            gameMode.handleCreativeModeItemAdd(creativeStack, 36 + hotbarSlot);
            return true;
        }

        return false;
    }

    @Nullable
    private static BlockHitResult findSupportHitResult(Level level, BlockPos targetPos, Player player, BlockHitResult originalHit) {
        // If originalHit already points to a solid neighbor adjacent to targetPos, use it directly
        BlockPos origNeighbor = originalHit.getBlockPos().relative(originalHit.getDirection());
        if (origNeighbor.equals(targetPos)) {
            BlockState baseState = level.getBlockState(originalHit.getBlockPos());
            if (!baseState.isAir() && baseState.getFluidState().isEmpty()) {
                return originalHit;
            }
        }

        // Otherwise find any solid adjacent block face that points into targetPos
        for (Direction dir : Direction.values()) {
            BlockPos neighbor = targetPos.relative(dir);
            BlockState neighborState = level.getBlockState(neighbor);
            if (!neighborState.isAir() && neighborState.getFluidState().isEmpty()) {
                Direction faceOnNeighbor = dir.getOpposite();
                Vec3 hitVec = Vec3.atCenterOf(neighbor).add(
                    faceOnNeighbor.getStepX() * 0.5,
                    faceOnNeighbor.getStepY() * 0.5,
                    faceOnNeighbor.getStepZ() * 0.5
                );
                return new BlockHitResult(hitVec, faceOnNeighbor, neighbor, false);
            }
        }

        return null;
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (placing || !enabled || !event.getLevel().isClientSide() || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }

        Player player = event.getEntity();
        if (player.getMainHandItem().is(Items.STICK)) {
            return;
        }

        SchematicData schematic = SchematicManager.getActiveSchematic();
        BlockPos origin = SchematicManager.getPlacementOrigin();
        if (schematic == null || origin == null) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        MultiPlayerGameMode gameMode = mc.gameMode;
        if (gameMode == null || mc.player == null) {
            return;
        }

        BlockPos clickedPos = event.getPos();
        Direction clickedFace = event.getFace() != null ? event.getFace() : Direction.UP;
        BlockPos adjacentPos = clickedPos.relative(clickedFace);

        // Determine if this click is targeting a block inside the schematic
        BlockPos targetPos = resolveTargetSchematicPos(mc, event.getLevel(), schematic, origin, clickedPos, clickedFace);
        if (targetPos == null) {
            // If clicking inside schematic bounds with a non-matching item, block unintended placement
            if (isInsideSchematic(schematic, origin, clickedPos) || isInsideSchematic(schematic, origin, adjacentPos)) {
                BlockState expected = getExpectedStateAtWorldPos(schematic, origin, clickedPos);
                if (expected == null || expected.isAir()) {
                    expected = getExpectedStateAtWorldPos(schematic, origin, adjacentPos);
                }
                if (expected != null && !expected.isAir() && !player.getMainHandItem().is(expected.getBlock().asItem())) {
                    event.setCanceled(true);
                }
            }
            return;
        }

        BlockState expected = getExpectedStateAtWorldPos(schematic, origin, targetPos);
        if (expected == null || expected.isAir()) {
            return;
        }

        Item wantedItem = expected.getBlock().asItem();
        if (!selectOrProvisionItem(player, gameMode, wantedItem)) {
            player.displayClientMessage(
                Component.literal("§c[EasyPlace] Missing item: " + wantedItem.getDescription().getString()),
                true
            );
            event.setCanceled(true);
            return;
        }

        HitResult mcHit = mc.hitResult;
        BlockHitResult baseHit = (mcHit instanceof BlockHitResult bhr)
            ? bhr
            : event.getHitVec();

        BlockHitResult placeHit = findSupportHitResult(event.getLevel(), targetPos, player, baseHit);
        if (placeHit == null) {
            player.displayClientMessage(
                Component.literal("§e[EasyPlace] No adjacent block support for " + wantedItem.getDescription().getString()),
                true
            );
            event.setCanceled(true);
            return;
        }

        placing = true;
        try {
            InteractionResult result = gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, placeHit);
            if (result.consumesAction()) {
                player.swing(InteractionHand.MAIN_HAND);
            }
        } finally {
            placing = false;
        }
        event.setCanceled(true);
    }
}
