package com.shortsactor.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.shortsactor.fakeplayer.ActorManager;
import com.shortsactor.network.OpenGuiPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * Registers /fakeplayer and /fp commands.
 */
public class FakePlayerCommand {

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        var root = CommandManager.literal("fakeplayer")
                .then(CommandManager.literal("gui")
                        .executes(ctx -> {
                            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                            ActorManager.getInstance().syncClient(player);
                            ServerPlayNetworking.send(player, new OpenGuiPayload());
                            return 1;
                        }))
                .then(CommandManager.literal("spawn")
                        .then(CommandManager.argument("name", StringArgumentType.word())
                                .executes(ctx -> {
                                    ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                    String name = StringArgumentType.getString(ctx, "name");
                                    return ActorManager.getInstance().spawnActor(player, name) ? 1 : 0;
                                })))
                .then(CommandManager.literal("remove")
                        .then(CommandManager.argument("name", StringArgumentType.word())
                                .executes(ctx -> {
                                    ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                    String name = StringArgumentType.getString(ctx, "name");
                                    return ActorManager.getInstance().removeActor(ctx.getSource().getServer(), name, player) ? 1 : 0;
                                })))
                .then(CommandManager.literal("record")
                        .then(CommandManager.argument("name", StringArgumentType.word())
                                .executes(ctx -> {
                                    ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                    String name = StringArgumentType.getString(ctx, "name");
                                    return ActorManager.getInstance().startRecording(player, name) ? 1 : 0;
                                })))
                .then(CommandManager.literal("stoprec")
                        .executes(ctx -> {
                            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                            if (!ActorManager.getInstance().stopRecording(player)) {
                                player.sendMessage(Text.literal("§e[ShortsActor] You are not currently recording."), false);
                                return 0;
                            }
                            return 1;
                        }))
                .then(CommandManager.literal("play")
                        .then(CommandManager.argument("name", StringArgumentType.word())
                                .executes(ctx -> {
                                    ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                    String name = StringArgumentType.getString(ctx, "name");
                                    ActorManager.getInstance().playActor(ctx.getSource().getServer(), name, player);
                                    return 1;
                                })))
                .then(CommandManager.literal("stop")
                        .then(CommandManager.argument("name", StringArgumentType.word())
                                .executes(ctx -> {
                                    String name = StringArgumentType.getString(ctx, "name");
                                    ActorManager.getInstance().stopActor(ctx.getSource().getServer(), name);
                                    return 1;
                                })))
                .then(CommandManager.literal("loop")
                        .then(CommandManager.argument("name", StringArgumentType.word())
                                .then(CommandManager.argument("enabled", BoolArgumentType.bool())
                                        .executes(ctx -> {
                                            String name = StringArgumentType.getString(ctx, "name");
                                            boolean enabled = BoolArgumentType.getBool(ctx, "enabled");
                                            ActorManager.ActorData data = ActorManager.getInstance().getActor(name);
                                            if (data != null) {
                                                data.loop = enabled;
                                                ActorManager.getInstance().syncAllClients(ctx.getSource().getServer());
                                                ctx.getSource().sendFeedback(() -> Text.literal("§a[ShortsActor] Loop for " + data.name + ": " + enabled), false);
                                                return 1;
                                            }
                                            return 0;
                                        }))))
                .then(CommandManager.literal("playall")
                        .executes(ctx -> {
                            ActorManager.getInstance().playAll(ctx.getSource().getServer());
                            return 1;
                        }))
                .then(CommandManager.literal("stopall")
                        .executes(ctx -> {
                            ActorManager.getInstance().stopAll(ctx.getSource().getServer());
                            return 1;
                        }));

        var registered = dispatcher.register(root);
        dispatcher.register(CommandManager.literal("fp").redirect(registered));
    }
}
