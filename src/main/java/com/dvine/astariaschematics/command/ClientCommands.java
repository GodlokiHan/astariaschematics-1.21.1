package com.dvine.astariaschematics.command;

import com.dvine.astariaschematics.astariaschematics;
import com.dvine.astariaschematics.schematic.SchematicData;
import com.dvine.astariaschematics.schematic.SchematicManager;
import com.dvine.astariaschematics.schematic.SchematicVerifier;
import com.dvine.astariaschematics.selection.EasyPlaceHandler;
import com.dvine.astariaschematics.selection.SelectionManager;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Mirror;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

@EventBusSubscriber(modid = astariaschematics.MODID, value = Dist.CLIENT)
public final class ClientCommands {
    private ClientCommands() {}

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(
            net.minecraft.commands.Commands.literal("schem")
                .then(net.minecraft.commands.Commands.literal("save")
                    .then(net.minecraft.commands.Commands.argument("name", StringArgumentType.word())
                        .executes(ctx -> {
                            String name = StringArgumentType.getString(ctx, "name");
                            Minecraft mc = Minecraft.getInstance();
                            BlockPos p1 = SelectionManager.getPos1();
                            BlockPos p2 = SelectionManager.getPos2();

                            if (mc.level == null || p1 == null || p2 == null) {
                                ctx.getSource().sendFailure(Component.literal("Set both Pos1 and Pos2 with a stick first."));
                                return 0;
                            }

                            try {
                                SchematicData data = SchematicData.captureFromLevel(name, mc.level, p1, p2);
                                BlockPos origin = new BlockPos(
                                    Math.min(p1.getX(), p2.getX()),
                                    Math.min(p1.getY(), p2.getY()),
                                    Math.min(p1.getZ(), p2.getZ())
                                );
                                SchematicManager.setActive(data, origin);
                                SchematicManager.saveActive(name);

                                ctx.getSource().sendSuccess(
                                    () -> Component.literal(String.format(
                                        "Saved '%s' (%dx%dx%d, %d palette entries) to schematics/%s.nbt",
                                        name, data.getWidth(), data.getHeight(), data.getLength(), data.getPaletteSize(), name
                                    )),
                                    false
                                );
                                return 1;
                            } catch (Exception e) {
                                ctx.getSource().sendFailure(Component.literal("Failed to save schematic: " + e.getMessage()));
                                return 0;
                            }
                        })
                    )
                )
                .then(net.minecraft.commands.Commands.literal("load")
                    .then(net.minecraft.commands.Commands.argument("name", StringArgumentType.word())
                        .executes(ctx -> {
                            String name = StringArgumentType.getString(ctx, "name");
                            Minecraft mc = Minecraft.getInstance();
                            BlockPos origin = mc.player != null ? mc.player.blockPosition() : BlockPos.ZERO;

                            try {
                                SchematicData loaded = SchematicManager.loadIntoActive(name, origin);

                                ctx.getSource().sendSuccess(
                                    () -> Component.literal(String.format(
                                        "Loaded '%s' (%dx%dx%d) at %s",
                                        loaded.getName(), loaded.getWidth(), loaded.getHeight(), loaded.getLength(), origin.toShortString()
                                    )),
                                    false
                                );
                                return 1;
                            } catch (Exception e) {
                                ctx.getSource().sendFailure(Component.literal("Failed to load schematic: " + e.getMessage()));
                                return 0;
                            }
                        })
                    )
                )
                .then(net.minecraft.commands.Commands.literal("here")
                    .executes(ctx -> {
                        Minecraft mc = Minecraft.getInstance();
                        if (SchematicManager.getActiveSchematic() == null) {
                            ctx.getSource().sendFailure(Component.literal("No active schematic loaded."));
                            return 0;
                        }
                        if (mc.player == null) {
                            ctx.getSource().sendFailure(Component.literal("Player not available."));
                            return 0;
                        }
                        BlockPos target = mc.player.blockPosition();
                        SchematicManager.moveOriginTo(target);
                        ctx.getSource().sendSuccess(
                            () -> Component.literal("Moved schematic origin to " + target.toShortString()),
                            false
                        );
                        return 1;
                    })
                )
                .then(net.minecraft.commands.Commands.literal("move")
                    .then(net.minecraft.commands.Commands.argument("x", IntegerArgumentType.integer())
                        .then(net.minecraft.commands.Commands.argument("y", IntegerArgumentType.integer())
                            .then(net.minecraft.commands.Commands.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> {
                                    if (SchematicManager.getActiveSchematic() == null) {
                                        ctx.getSource().sendFailure(Component.literal("No active schematic loaded."));
                                        return 0;
                                    }
                                    int x = IntegerArgumentType.getInteger(ctx, "x");
                                    int y = IntegerArgumentType.getInteger(ctx, "y");
                                    int z = IntegerArgumentType.getInteger(ctx, "z");
                                    BlockPos target = new BlockPos(x, y, z);
                                    SchematicManager.moveOriginTo(target);
                                    ctx.getSource().sendSuccess(
                                        () -> Component.literal("Moved schematic origin to " + target.toShortString()),
                                        false
                                    );
                                    return 1;
                                })
                            )
                        )
                    )
                )
                .then(net.minecraft.commands.Commands.literal("rotate")
                    .executes(ctx -> {
                        if (SchematicManager.getActiveSchematic() == null) {
                            ctx.getSource().sendFailure(Component.literal("No active schematic loaded."));
                            return 0;
                        }
                        SchematicManager.rotateActiveClockwise90();
                        SchematicData current = SchematicManager.getActiveSchematic();
                        ctx.getSource().sendSuccess(
                            () -> Component.literal(String.format(
                                "Rotated schematic 90° clockwise (new size: %dx%dx%d)",
                                current.getWidth(), current.getHeight(), current.getLength()
                            )),
                            false
                        );
                        return 1;
                    })
                )
                .then(net.minecraft.commands.Commands.literal("mirror")
                    .then(net.minecraft.commands.Commands.argument("axis", StringArgumentType.word())
                        .executes(ctx -> {
                            if (SchematicManager.getActiveSchematic() == null) {
                                ctx.getSource().sendFailure(Component.literal("No active schematic loaded."));
                                return 0;
                            }
                            String axis = StringArgumentType.getString(ctx, "axis").toLowerCase();
                            Mirror mirror = switch (axis) {
                                case "x", "front_back" -> Mirror.FRONT_BACK;
                                case "z", "left_right" -> Mirror.LEFT_RIGHT;
                                default -> null;
                            };
                            if (mirror == null) {
                                ctx.getSource().sendFailure(Component.literal("Axis must be 'x' or 'z'."));
                                return 0;
                            }
                            SchematicManager.mirrorActive(mirror);
                            ctx.getSource().sendSuccess(
                                () -> Component.literal("Mirrored schematic along " + axis),
                                false
                            );
                            return 1;
                        })
                    )
                )
                .then(net.minecraft.commands.Commands.literal("clear")
                    .executes(ctx -> {
                        SelectionManager.clear();
                        SchematicManager.setActive(null, null);
                        ctx.getSource().sendSuccess(() -> Component.literal("Cleared selection and active schematic."), false);
                        return 1;
                    })
                )
                .then(net.minecraft.commands.Commands.literal("verify")
                    .executes(ctx -> {
                        if (SchematicManager.getActiveSchematic() == null) {
                            ctx.getSource().sendFailure(Component.literal("No active schematic loaded."));
                            return 0;
                        }
                        SchematicVerifier.runVerification();
                        ctx.getSource().sendSuccess(
                            () -> Component.literal(SchematicVerifier.getSummary()),
                            false
                        );
                        return 1;
                    })
                )
                .then(net.minecraft.commands.Commands.literal("easyplace")
                    .executes(ctx -> {
                        boolean nowEnabled = EasyPlaceHandler.toggle();
                        ctx.getSource().sendSuccess(
                            () -> Component.literal("Easy Place mode: " + (nowEnabled ? "ENABLED" : "DISABLED")),
                            false
                        );
                        return 1;
                    })
                )
        );
    }
}
