package com.dvine.astariaschematics.schematic;

import com.dvine.astariaschematics.render.SchematicRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Path;

public final class SchematicManager {
    @Nullable
    private static SchematicData activeSchematic = null;
    @Nullable
    private static BlockPos placementOrigin = null;

    private SchematicManager() {}

    public static Path getSchematicsDirectory() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("schematics");
    }

    public static void setActive(@Nullable SchematicData schematic, @Nullable BlockPos origin) {
        activeSchematic = schematic;
        placementOrigin = origin != null ? origin.immutable() : null;
        SchematicRenderer.markDirty();
    }

    public static void setPlacementOrigin(@Nullable BlockPos origin) {
        placementOrigin = origin != null ? origin.immutable() : null;
    }

    public static void moveOriginBy(int dx, int dy, int dz) {
        if (placementOrigin == null) {
            return;
        }
        placementOrigin = placementOrigin.offset(dx, dy, dz);
    }

    public static void moveOriginTo(BlockPos newOrigin) {
        placementOrigin = newOrigin.immutable();
    }

    public static void rotateActiveClockwise90() {
        if (activeSchematic == null) {
            return;
        }
        activeSchematic = activeSchematic.rotateClockwise90();
        SchematicRenderer.markDirty();
    }

    public static void mirrorActive(Mirror mirror) {
        if (activeSchematic == null) {
            return;
        }
        activeSchematic = activeSchematic.mirror(mirror);
        SchematicRenderer.markDirty();
    }

    @Nullable
    public static SchematicData getActiveSchematic() {
        return activeSchematic;
    }

    @Nullable
    public static BlockPos getPlacementOrigin() {
        return placementOrigin;
    }

    public static Path saveActive(String fileName) throws IOException {
        if (activeSchematic == null) {
            throw new IllegalStateException("No active schematic to save");
        }
        String cleanName = fileName.endsWith(".nbt") ? fileName : fileName + ".nbt";
        Path target = getSchematicsDirectory().resolve(cleanName);
        activeSchematic.saveToFile(target);
        return target;
    }

    public static SchematicData loadIntoActive(String fileName, @Nullable BlockPos origin) throws IOException {
        String cleanName = fileName.endsWith(".nbt") ? fileName : fileName + ".nbt";
        Path target = getSchematicsDirectory().resolve(cleanName);
        Minecraft mc = Minecraft.getInstance();
        SchematicData loaded = SchematicData.loadFromFile(target, mc.level);
        BlockPos fallbackOrigin = mc.player != null ? mc.player.blockPosition() : BlockPos.ZERO;
        setActive(loaded, origin != null ? origin : fallbackOrigin);
        return loaded;
    }
}
