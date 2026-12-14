package com.shortsactor;

import com.shortsactor.command.FakePlayerCommand;
import com.shortsactor.fakeplayer.ActorManager;
import com.shortsactor.fakeplayer.ActorPlayerEntity;
import com.shortsactor.network.ActorActionPayload;
import com.shortsactor.network.OpenGuiPayload;
import com.shortsactor.network.SyncActorsPayload;
import com.shortsactor.recording.ActionFrame;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ShortsActorMod implements ModInitializer {

    public static final String MOD_ID = "shortsactor";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing ShortsActor for Minecraft 1.21.11");

        // Register networking payloads
        PayloadTypeRegistry.playC2S().register(ActorActionPayload.ID, ActorActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncActorsPayload.ID, SyncActorsPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(OpenGuiPayload.ID, OpenGuiPayload.CODEC);

        // Handle client GUI & keybind actions
        ServerPlayNetworking.registerGlobalReceiver(ActorActionPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            MinecraftServer server = context.server();
            server.execute(() -> handleAction(server, player, payload));
        });

        // Register commands (/fakeplayer & /fp)
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                FakePlayerCommand.register(dispatcher)
        );

        // Tick recording & playback
        ServerTickEvents.END_SERVER_TICK.register(server -> ActorManager.getInstance().onServerTick(server));

        // Capture world interactions while in POV recording mode
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
            if (!world.isClient() && player instanceof ServerPlayerEntity sp && !(sp instanceof ActorPlayerEntity)) {
                ActorManager.getInstance().recordInteraction(sp, ActionFrame.InteractionType.ATTACK_BLOCK, hand, pos, direction, null);
            }
            return ActionResult.PASS;
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!world.isClient() && player instanceof ServerPlayerEntity sp && !(sp instanceof ActorPlayerEntity)) {
                ActorManager.getInstance().recordInteraction(sp, ActionFrame.InteractionType.ATTACK_ENTITY, hand, null, null, null);
            }
            return ActionResult.PASS;
        });

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (!world.isClient() && player instanceof ServerPlayerEntity sp && !(sp instanceof ActorPlayerEntity)) {
                ActorManager.getInstance().recordInteraction(
                        sp,
                        ActionFrame.InteractionType.USE_BLOCK,
                        hand,
                        hitResult.getBlockPos(),
                        hitResult.getSide(),
                        hitResult.getPos()
                );
            }
            return ActionResult.PASS;
        });

        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (!world.isClient() && player instanceof ServerPlayerEntity sp && !(sp instanceof ActorPlayerEntity)) {
                ActorManager.getInstance().recordInteraction(sp, ActionFrame.InteractionType.USE_ITEM, hand, null, null, null);
            }
            return ActionResult.PASS;
        });

        // Sync state when a real player joins; clean up if they disconnect mid-recording
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (!(handler.player instanceof ActorPlayerEntity)) {
                ActorManager.getInstance().syncClient(handler.player);
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (!(handler.player instanceof ActorPlayerEntity)) {
                ActorManager.getInstance().onPlayerDisconnect(handler.player);
            }
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> ActorManager.getInstance().onServerStopping(server));
    }

    private void handleAction(MinecraftServer server, ServerPlayerEntity player, ActorActionPayload payload) {
        ActorManager manager = ActorManager.getInstance();
        switch (payload.action()) {
            case SPAWN -> manager.spawnActor(player, payload.actorName());
            case REMOVE -> manager.removeActor(server, payload.actorName(), player);
            case START_RECORDING -> manager.startRecording(player, payload.actorName());
            case STOP_RECORDING -> manager.stopRecording(player);
            case PLAY -> manager.playActor(server, payload.actorName(), player);
            case STOP -> manager.stopActor(server, payload.actorName());
            case TOGGLE_LOOP -> manager.toggleLoop(server, payload.actorName());
            case TELEPORT_HERE -> manager.teleportActorHere(player, payload.actorName());
            case PLAY_ALL -> manager.playAll(server);
            case STOP_ALL -> manager.stopAll(server);
            case SET_AUTO_PLAY -> manager.setAutoPlayOnStop(payload.flag(), server);
            case REQUEST_SYNC -> manager.syncClient(player);
        }
    }
}
