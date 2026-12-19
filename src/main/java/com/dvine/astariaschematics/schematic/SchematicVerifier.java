package com.dvine.astariaschematics.schematic;

import com.dvine.astariaschematics.astariaschematics;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = astariaschematics.MODID, value = Dist.CLIENT)
public final class SchematicVerifier {
    private static boolean enabled = true;
    private static int tickCounter = 0;

    private static int matchedCount = 0;
    private static int missingCount = 0;
    private static int wrongBlockCount = 0;
    private static int wrongStateCount = 0;

    private static final List<BlockPos> missingPositions = new ArrayList<>();
    private static final List<BlockPos> mismatchPositions = new ArrayList<>();

    private SchematicVerifier() {}

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
        if (!enabled) {
            clearResults();
        } else {
            runVerification();
        }
    }

    public static void clearResults() {
        matchedCount = 0;
        missingCount = 0;
        wrongBlockCount = 0;
        wrongStateCount = 0;
        missingPositions.clear();
        mismatchPositions.clear();
    }

    public static List<BlockPos> getMissingPositions() {
        return missingPositions;
    }

    public static List<BlockPos> getMismatchPositions() {
        return mismatchPositions;
    }

    public static String getSummary() {
        return String.format(
            "Match: %d | Missing: %d | Wrong Block: %d | Wrong State: %d",
            matchedCount, missingCount, wrongBlockCount, wrongStateCount
        );
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!enabled) {
            return;
        }
        tickCounter++;
        if (tickCounter % 10 == 0) {
            runVerification();
        }
    }

    public static void runVerification() {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        SchematicData schematic = SchematicManager.getActiveSchematic();
        BlockPos origin = SchematicManager.getPlacementOrigin();

        if (level == null || schematic == null || origin == null) {
            clearResults();
            return;
        }

        int matched = 0;
        int missing = 0;
        int wrongBlock = 0;
        int wrongState = 0;

        List<BlockPos> nextMissing = new ArrayList<>();
        List<BlockPos> nextMismatch = new ArrayList<>();

        BlockPos.MutableBlockPos worldPos = new BlockPos.MutableBlockPos();

        for (int y = 0; y < schematic.getHeight(); y++) {
            for (int z = 0; z < schematic.getLength(); z++) {
                for (int x = 0; x < schematic.getWidth(); x++) {
                    BlockState expected = schematic.getBlockState(x, y, z);
                    if (expected.isAir()) {
                        continue;
                    }

                    worldPos.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    if (!level.isLoaded(worldPos)) {
                        continue;
                    }

                    BlockState actual = level.getBlockState(worldPos);
                    if (actual.equals(expected)) {
                        matched++;
                    } else if (actual.isAir()) {
                        missing++;
                        nextMissing.add(worldPos.immutable());
                    } else if (actual.getBlock() != expected.getBlock()) {
                        wrongBlock++;
                        nextMismatch.add(worldPos.immutable());
                    } else {
                        wrongState++;
                        nextMismatch.add(worldPos.immutable());
                    }
                }
            }
        }

        matchedCount = matched;
        missingCount = missing;
        wrongBlockCount = wrongBlock;
        wrongStateCount = wrongState;

        missingPositions.clear();
        missingPositions.addAll(nextMissing);

        mismatchPositions.clear();
        mismatchPositions.addAll(nextMismatch);
    }
}
