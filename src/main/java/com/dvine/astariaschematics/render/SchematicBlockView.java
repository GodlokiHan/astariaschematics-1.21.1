package com.dvine.astariaschematics.render;

import com.dvine.astariaschematics.schematic.SchematicData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

public final class SchematicBlockView implements BlockAndTintGetter {
    private final SchematicData schematic;
    @Nullable
    private final Level fallbackLevel;

    public SchematicBlockView(SchematicData schematic, @Nullable Level fallbackLevel) {
        this.schematic = schematic;
        this.fallbackLevel = fallbackLevel;
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        if (x < 0 || x >= schematic.getWidth() || y < 0 || y >= schematic.getHeight() || z < 0 || z >= schematic.getLength()) {
            return Blocks.AIR.defaultBlockState();
        }
        return schematic.getBlockState(x, y, z);
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return getBlockState(pos).getFluidState();
    }

    @Nullable
    @Override
    public BlockEntity getBlockEntity(BlockPos pos) {
        return null;
    }

    @Override
    public float getShade(Direction direction, boolean shade) {
        return fallbackLevel != null ? fallbackLevel.getShade(direction, shade) : 1.0f;
    }

    @Override
    public LevelLightEngine getLightEngine() {
        return fallbackLevel != null ? fallbackLevel.getLightEngine() : null;
    }

    @Override
    public int getBlockTint(BlockPos pos, ColorResolver resolver) {
        return fallbackLevel != null ? fallbackLevel.getBlockTint(pos, resolver) : 0xFFFFFF;
    }

    @Override
    public int getHeight() {
        return schematic.getHeight();
    }

    @Override
    public int getMinBuildHeight() {
        return 0;
    }
}
