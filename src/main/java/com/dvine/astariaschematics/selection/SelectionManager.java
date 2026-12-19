package com.dvine.astariaschematics.selection;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

public final class SelectionManager {
    @Nullable
    private static BlockPos pos1 = null;
    @Nullable
    private static BlockPos pos2 = null;

    private SelectionManager() {}

    public static void setPos1(@Nullable BlockPos pos) {
        pos1 = pos != null ? pos.immutable() : null;
    }

    public static void setPos2(@Nullable BlockPos pos) {
        pos2 = pos != null ? pos.immutable() : null;
    }

    @Nullable
    public static BlockPos getPos1() {
        return pos1;
    }

    @Nullable
    public static BlockPos getPos2() {
        return pos2;
    }

    public static void clear() {
        pos1 = null;
        pos2 = null;
    }

    public static boolean hasCompleteSelection() {
        return pos1 != null && pos2 != null;
    }

    @Nullable
    public static AABB getSelectionBox() {
        if (pos1 == null && pos2 == null) {
            return null;
        }
        BlockPos a = pos1 != null ? pos1 : pos2;
        BlockPos b = pos2 != null ? pos2 : pos1;

        int minX = Math.min(a.getX(), b.getX());
        int minY = Math.min(a.getY(), b.getY());
        int minZ = Math.min(a.getZ(), b.getZ());
        int maxX = Math.max(a.getX(), b.getX()) + 1;
        int maxY = Math.max(a.getY(), b.getY()) + 1;
        int maxZ = Math.max(a.getZ(), b.getZ()) + 1;

        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }
}
