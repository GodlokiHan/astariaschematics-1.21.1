package com.dvine.astariaschematics.schematic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SchematicData {
    private final String name;
    private final int width;
    private final int height;
    private final int length;
    private final List<BlockState> palette;
    private final int[] blockIndices;

    public SchematicData(String name, int width, int height, int length, List<BlockState> palette, int[] blockIndices) {
        this.name = name;
        this.width = width;
        this.height = height;
        this.length = length;
        this.palette = palette;
        this.blockIndices = blockIndices;
    }

    public static SchematicData captureFromLevel(String name, Level level, BlockPos pos1, BlockPos pos2) {
        int minX = Math.min(pos1.getX(), pos2.getX());
        int minY = Math.min(pos1.getY(), pos2.getY());
        int minZ = Math.min(pos1.getZ(), pos2.getZ());
        int maxX = Math.max(pos1.getX(), pos2.getX());
        int maxY = Math.max(pos1.getY(), pos2.getY());
        int maxZ = Math.max(pos1.getZ(), pos2.getZ());

        int width = maxX - minX + 1;
        int height = maxY - minY + 1;
        int length = maxZ - minZ + 1;

        List<BlockState> palette = new ArrayList<>();
        Map<BlockState, Integer> paletteMap = new HashMap<>();

        // Index 0 convention: AIR
        palette.add(Blocks.AIR.defaultBlockState());
        paletteMap.put(Blocks.AIR.defaultBlockState(), 0);

        int[] indices = new int[width * height * length];
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int y = 0; y < height; y++) {
            for (int z = 0; z < length; z++) {
                for (int x = 0; x < width; x++) {
                    cursor.set(minX + x, minY + y, minZ + z);
                    BlockState state = level.getBlockState(cursor);
                    int paletteId = paletteMap.computeIfAbsent(state, s -> {
                        int id = palette.size();
                        palette.add(s);
                        return id;
                    });
                    indices[index(x, y, z, width, length)] = paletteId;
                }
            }
        }

        return new SchematicData(name, width, height, length, palette, indices);
    }

    public SchematicData rotateClockwise90() {
        int newWidth = this.length;
        int newHeight = this.height;
        int newLength = this.width;

        List<BlockState> newPalette = new ArrayList<>();
        Map<BlockState, Integer> newPaletteMap = new HashMap<>();
        newPalette.add(Blocks.AIR.defaultBlockState());
        newPaletteMap.put(Blocks.AIR.defaultBlockState(), 0);

        int[] newIndices = new int[newWidth * newHeight * newLength];

        for (int y = 0; y < height; y++) {
            for (int z = 0; z < length; z++) {
                for (int x = 0; x < width; x++) {
                    BlockState original = getBlockState(x, y, z);
                    BlockState rotated = original.rotate(Rotation.CLOCKWISE_90);

                    int nx = (length - 1) - z;
                    int ny = y;
                    int nz = x;

                    int id = newPaletteMap.computeIfAbsent(rotated, s -> {
                        int nextId = newPalette.size();
                        newPalette.add(s);
                        return nextId;
                    });
                    newIndices[index(nx, ny, nz, newWidth, newLength)] = id;
                }
            }
        }

        return new SchematicData(this.name, newWidth, newHeight, newLength, newPalette, newIndices);
    }

    public SchematicData mirror(Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return this;
        }

        List<BlockState> newPalette = new ArrayList<>();
        Map<BlockState, Integer> newPaletteMap = new HashMap<>();
        newPalette.add(Blocks.AIR.defaultBlockState());
        newPaletteMap.put(Blocks.AIR.defaultBlockState(), 0);

        int[] newIndices = new int[width * height * length];

        for (int y = 0; y < height; y++) {
            for (int z = 0; z < length; z++) {
                for (int x = 0; x < width; x++) {
                    BlockState original = getBlockState(x, y, z);
                    BlockState mirrored = original.mirror(mirror);

                    int nx = (mirror == Mirror.FRONT_BACK) ? (width - 1) - x : x;
                    int ny = y;
                    int nz = (mirror == Mirror.LEFT_RIGHT) ? (length - 1) - z : z;

                    int id = newPaletteMap.computeIfAbsent(mirrored, s -> {
                        int nextId = newPalette.size();
                        newPalette.add(s);
                        return nextId;
                    });
                    newIndices[index(nx, ny, nz, width, length)] = id;
                }
            }
        }

        return new SchematicData(this.name, this.width, this.height, this.length, newPalette, newIndices);
    }

    public BlockState getBlockState(int x, int y, int z) {
        if (x < 0 || x >= width || y < 0 || y >= height || z < 0 || z >= length) {
            return Blocks.AIR.defaultBlockState();
        }
        int id = blockIndices[index(x, y, z, width, length)];
        return (id >= 0 && id < palette.size()) ? palette.get(id) : Blocks.AIR.defaultBlockState();
    }

    public static int index(int x, int y, int z, int width, int length) {
        return (y * length + z) * width + x;
    }

    public String getName() { return name; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getLength() { return length; }
    public int getPaletteSize() { return palette.size(); }

    public CompoundTag toNbt() {
        CompoundTag root = new CompoundTag();
        root.putString("Name", name);
        root.putInt("Width", width);
        root.putInt("Height", height);
        root.putInt("Length", length);

        ListTag paletteTag = new ListTag();
        for (BlockState state : palette) {
            paletteTag.add(NbtUtils.writeBlockState(state));
        }
        root.put("Palette", paletteTag);
        root.putIntArray("BlockIndices", blockIndices);
        return root;
    }

    public static SchematicData fromNbt(CompoundTag root, HolderGetter<Block> blockLookup) {
        String name = root.getString("Name");
        int width = root.getInt("Width");
        int height = root.getInt("Height");
        int length = root.getInt("Length");

        List<BlockState> palette = new ArrayList<>();
        ListTag paletteTag = root.getList("Palette", Tag.TAG_COMPOUND);
        for (int i = 0; i < paletteTag.size(); i++) {
            palette.add(NbtUtils.readBlockState(blockLookup, paletteTag.getCompound(i)));
        }
        if (palette.isEmpty()) {
            palette.add(Blocks.AIR.defaultBlockState());
        }

        int[] indices = root.getIntArray("BlockIndices");
        if (indices.length != width * height * length) {
            indices = new int[width * height * length];
        }

        return new SchematicData(name, width, height, length, palette, indices);
    }

    public void saveToFile(Path filePath) throws IOException {
        Files.createDirectories(filePath.getParent());
        NbtIo.writeCompressed(this.toNbt(), filePath);
    }

    public static SchematicData loadFromFile(Path filePath, Level level) throws IOException {
        CompoundTag root = NbtIo.readCompressed(filePath, NbtAccounter.unlimitedHeap());
        HolderGetter<Block> lookup = level != null
            ? level.holderLookup(Registries.BLOCK)
            : BuiltInRegistries.BLOCK.asLookup();
        return fromNbt(root, lookup);
    }
}
