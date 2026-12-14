from pathlib import Path

source = r'''package com.shortsactor.fakeplayer;

import com.mojang.authlib.GameProfile;
import com.shortsactor.network.SyncActorsPayload;
import com.shortsactor.recording.ActionFrame;
import com.shortsactor.recording.RecordingSession;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.packet.c2s.common.SyncedClientOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ConnectedClientData;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Uuids;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Central server-side manager for spawning fake players, POV recording, and tick playback.
 */
public class ActorManager {

    private static final ActorManager INSTANCE = new ActorManager();

    public static ActorManager getInstance() {
        return INSTANCE;
    }

    public static class ActorData {
        public final String name;
        public final UUID uuid;
        @Nullable
        public ActorPlayerEntity entity;
        public ServerWorld world;
        public double x;
        public double y;
        public double z;
        public float yaw;
        public float pitch;
        public List<ItemStack> inventory = new ArrayList<>();
        public int selectedSlot = 0;

        public List<ActionFrame> frames = new ArrayList<>();
        public boolean playing = false;
        public boolean loop = false;
        public int playbackIndex = 0;

        public ActorData(String name, UUID uuid, ServerWorld world, double x, double y, double z, float yaw, float pitch) {
            this.name = name;
            this.uuid = uuid;
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
        }
    }

    private static class PendingInteraction {
        ActionFrame.InteractionType type = ActionFrame.InteractionType.NONE;
        @Nullable Hand hand;
        @Nullable BlockPos blockPos;
        @Nullable Direction direction;
        @Nullable Vec3d hitPos;
    }

    private final Map<String, ActorData> actors = new LinkedHashMap<>();
    private final Map<UUID, RecordingSession> activeSessions = new HashMap<>();
    private final Map<UUID, PendingInteraction> pendingInteractions = new HashMap<>();
    private boolean autoPlayOnStop = true;

    private ActorManager() {
    }

    public boolean isAutoPlayOnStop() {
        return autoPlayOnStop;
    }

    public void setAutoPlayOnStop(boolean autoPlayOnStop, MinecraftServer server) {
        this.autoPlayOnStop = autoPlayOnStop;
        syncAllClients(server);
    }

    public boolean isRecording(UUID playerUuid) {
        return activeSessions.containsKey(playerUuid);
    }

    public Collection<ActorData> getActors() {
        return actors.values();
    }

    @Nullable
    public ActorData getActor(String name) {
        return actors.get(name.toLowerCase(Locale.ROOT));
    }

    public boolean spawnActor(ServerPlayerEntity requester, String rawName) {
        String name = rawName.trim();
        if (name.isEmpty() || name.length() > 16 || !name.matches("[a-zA-Z0-9_]+")) {
            requester.sendMessage(Text.literal("§c[ShortsActor] Invalid name! Use 1-16 letters, numbers, or underscores."), false);
            return false;
        }

        String key = name.toLowerCase(Locale.ROOT);
        if (actors.containsKey(key)) {
            requester.sendMessage(Text.literal("§c[ShortsActor] Fake player '" + name + "' already exists!"), false);
            return false;
        }

        MinecraftServer server = requester.getEntityWorld().getServer();
        if (server == null) return false;

        if (server.getPlayerManager().getPlayer(name) != null) {
            requester.sendMessage(Text.literal("§c[ShortsActor] A player named '" + name + "' is already online!"), false);
            return false;
        }

        UUID uuid = Uuids.getOfflinePlayerUuid(name);
        ServerWorld world = requester.getEntityWorld();
        ActorData data = new ActorData(
                name, uuid, world,
                requester.getX(), requester.getY(), requester.getZ(),
                requester.getYaw(), requester.getPitch()
        );

        // Copy requester's current held items/hotbar as starting gear if desired, or keep empty
        spawnEntityForData(server, data);
        actors.put(key, data);

        requester.sendMessage(Text.literal("§a[ShortsActor] Spawned fake player §f" + name + "§a."), false);
        syncAllClients(server);
        return true;
    }

    private void spawnEntityForData(MinecraftServer server, ActorData data) {
        GameProfile profile = new GameProfile(data.uuid, data.name);
        FakeClientConnection connection = new FakeClientConnection(NetworkSide.SERVERBOUND);
        ActorPlayerEntity actor = new ActorPlayerEntity(server, data.world, profile, SyncedClientOptions.createDefault());

        server.getPlayerManager().onPlayerConnect(connection, actor, ConnectedClientData.createDefault(profile, false));
        actor.networkHandler = new FakeServerPlayNetworkHandler(server, connection, actor, ConnectedClientData.createDefault(profile, false));

        actor.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
        actor.teleport(data.world, data.x, data.y, data.z, Set.of(), data.yaw, data.pitch, false);
        actor.setHeadYaw(data.yaw);
        actor.setBodyYaw(data.yaw);

        // Restore saved inventory if any
        if (!data.inventory.isEmpty()) {
            int size = Math.min(actor.getInventory().size(), data.inventory.size());
            for (int i = 0; i < size; i++) {
                actor.getInventory().setStack(i, data.inventory.get(i).copy());
            }
            actor.getInventory().setSelectedSlot(data.selectedSlot);
        }

        data.entity = actor;
    }

    private void despawnEntityOnly(MinecraftServer server, ActorData data) {
        if (data.entity != null) {
            // Save inventory before removing
            int invSize = data.entity.getInventory().size();
            data.inventory = new ArrayList<>(invSize);
            for (int i = 0; i < invSize; i++) {
                data.inventory.add(data.entity.getInventory().getStack(i).copy());
            }
            data.selectedSlot = data.entity.getInventory().getSelectedSlot();
            data.world = data.entity.getEntityWorld();
            data.x = data.entity.getX();
            data.y = data.entity.getY();
            data.z = data.entity.getZ();
            data.yaw = data.entity.getYaw();
            data.pitch = data.entity.getPitch();

            server.getPlayerManager().remove(data.entity);
            data.entity = null;
        }
    }

    public boolean removeActor(MinecraftServer server, String name, @Nullable ServerPlayerEntity feedbackTarget) {
        String key = name.toLowerCase(Locale.ROOT);
        ActorData data = actors.get(key);
        if (data == null) {
            if (feedbackTarget != null) {
                feedbackTarget.sendMessage(Text.literal("§c[ShortsActor] Fake player '" + name + "' not found."), false);
            }
            return false;
        }

        // If someone is currently recording this actor, stop recording first
        for (RecordingSession session : new ArrayList<>(activeSessions.values())) {
            if (session.actorName.equalsIgnoreCase(data.name)) {
                ServerPlayerEntity controller = server.getPlayerManager().getPlayer(session.controllerUuid);
                if (controller != null) {
                    stopRecording(controller);
                }
            }
        }

        despawnEntityOnly(server, data);
        actors.remove(key);

        if (feedbackTarget != null) {
            feedbackTarget.sendMessage(Text.literal("§e[ShortsActor] Removed fake player §f" + data.name + "§e."), false);
        }
        syncAllClients(server);
        return true;
    }

    public boolean startRecording(ServerPlayerEntity realPlayer, String actorName) {
        MinecraftServer server = realPlayer.getEntityWorld().getServer();
        if (server == null) return false;

        if (activeSessions.containsKey(realPlayer.getUuid())) {
            realPlayer.sendMessage(Text.literal("§c[ShortsActor] You are already recording! Stop current recording first."), false);
            return false;
        }

        ActorData data = getActor(actorName);
        if (data == null) {
            realPlayer.sendMessage(Text.literal("§c[ShortsActor] Fake player '" + actorName + "' not found."), false);
            return false;
        }

        // Stop playback if the actor was currently playing
        data.playing = false;
        data.playbackIndex = 0;

        // Save real player's personal POV
        RecordingSession session = new RecordingSession(realPlayer, data.name);
        activeSessions.put(realPlayer.getUuid(), session);

        // Save & hide the fake player entity so it doesn't block the player's camera
        despawnEntityOnly(server, data);

        // If actor had inventory, give it to realPlayer; otherwise keep realPlayer's current items for convenience
        boolean actorHasItems = data.inventory.stream().anyMatch(s -> !s.isEmpty());
        if (actorHasItems) {
            int size = Math.min(realPlayer.getInventory().size(), data.inventory.size());
            for (int i = 0; i < size; i++) {
                realPlayer.getInventory().setStack(i, data.inventory.get(i).copy());
            }
            realPlayer.getInventory().setSelectedSlot(data.selectedSlot);
            realPlayer.currentScreenHandler.sendContentUpdates();
        }

        // Move real player into the fake player's POV
        realPlayer.teleport(data.world, data.x, data.y, data.z, Set.of(), data.yaw, data.pitch, false);
        realPlayer.setHeadYaw(data.yaw);
        realPlayer.setVelocity(0, 0, 0);
        realPlayer.velocityDirty = true;

        realPlayer.sendMessage(Text.literal("§c● REC §fNow controlling §e" + data.name + "§f! Press §a[K] §fto stop & return to your POV."), false);
        syncClient(realPlayer);
        return true;
    }

    public boolean stopRecording(ServerPlayerEntity realPlayer) {
        MinecraftServer server = realPlayer.getEntityWorld().getServer();
        if (server == null) return false;

        RecordingSession session = activeSessions.remove(realPlayer.getUuid());
        if (session == null) {
            return false;
        }
        pendingInteractions.remove(realPlayer.getUuid());

        ActorData data = getActor(session.actorName);
        if (data != null) {
            data.frames = new ArrayList<>(session.frames);

            // Capture the final inventory the player used during recording for the actor
            int invSize = realPlayer.getInventory().size();
            data.inventory = new ArrayList<>(invSize);
            for (int i = 0; i < invSize; i++) {
                data.inventory.add(realPlayer.getInventory().getStack(i).copy());
            }
            data.selectedSlot = realPlayer.getInventory().getSelectedSlot();

            // Position actor at start of recording if auto-playing, or at end of recording
            if (!data.frames.isEmpty()) {
                ActionFrame start = data.frames.get(0);
                data.x = start.x;
                data.y = start.y;
                data.z = start.z;
                data.yaw = start.yaw;
                data.pitch = start.pitch;
            }
        }

        // Restore real player's personal POV
        session.restoreRealPlayer(realPlayer);

        // Respawn the fake player entity
        if (data != null) {
            spawnEntityForData(server, data);
            if (autoPlayOnStop && !data.frames.isEmpty()) {
                data.playbackIndex = 0;
                data.playing = true;
                realPlayer.sendMessage(Text.literal("§a[ShortsActor] Returned to your POV! §e" + data.name + " §ais now playing (" + data.frames.size() + " ticks)."), false);
            } else {
                realPlayer.sendMessage(Text.literal("§a[ShortsActor] Recording saved for §e" + data.name + " §a(" + data.frames.size() + " ticks)."), false);
            }
        }

        syncAllClients(server);
        return true;
    }

    public void playActor(MinecraftServer server, String name, @Nullable ServerPlayerEntity feedback) {
        ActorData data = getActor(name);
        if (data == null) {
            if (feedback != null) feedback.sendMessage(Text.literal("§c[ShortsActor] Actor not found."), false);
            return;
        }
        if (data.frames.isEmpty()) {
            if (feedback != null) feedback.sendMessage(Text.literal("§e[ShortsActor] No recording for " + data.name + " yet!"), false);
            return;
        }
        data.playbackIndex = 0;
        data.playing = true;
        syncAllClients(server);
    }

    public void stopActor(MinecraftServer server, String name) {
        ActorData data = getActor(name);
        if (data != null) {
            data.playing = false;
            data.playbackIndex = 0;
            syncAllClients(server);
        }
    }

    public void toggleLoop(MinecraftServer server, String name) {
        ActorData data = getActor(name);
        if (data != null) {
            data.loop = !data.loop;
            syncAllClients(server);
        }
    }

    public void teleportActorHere(ServerPlayerEntity requester, String name) {
        ActorData data = getActor(name);
        if (data == null) return;
        data.world = requester.getEntityWorld();
        data.x = requester.getX();
        data.y = requester.getY();
        data.z = requester.getZ();
        data.yaw = requester.getYaw();
        data.pitch = requester.getPitch();
        if (data.entity != null) {
            data.entity.teleport(data.world, data.x, data.y, data.z, Set.of(), data.yaw, data.pitch, false);
            data.entity.setHeadYaw(data.yaw);
        }
        syncAllClients(requester.getEntityWorld().getServer());
    }

    public void playAll(MinecraftServer server) {
        for (ActorData data : actors.values()) {
            if (!data.frames.isEmpty() && data.entity != null) {
                data.playbackIndex = 0;
                data.playing = true;
            }
        }
        syncAllClients(server);
    }

    public void stopAll(MinecraftServer server) {
        for (ActorData data : actors.values()) {
            data.playing = false;
            data.playbackIndex = 0;
        }
        syncAllClients(server);
    }

    public void recordInteraction(
            ServerPlayerEntity player,
            ActionFrame.InteractionType type,
            @Nullable Hand hand,
            @Nullable BlockPos blockPos,
            @Nullable Direction direction,
            @Nullable Vec3d hitPos
    ) {
        if (!activeSessions.containsKey(player.getUuid())) return;
        PendingInteraction pi = new PendingInteraction();
        pi.type = type;
        pi.hand = hand;
        pi.blockPos = blockPos;
        pi.direction = direction;
        pi.hitPos = hitPos;
        pendingInteractions.put(player.getUuid(), pi);
    }

    public void onServerTick(MinecraftServer server) {
        // 1. Capture frames for any active POV recording sessions
        for (RecordingSession session : new ArrayList<>(activeSessions.values())) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(session.controllerUuid);
            if (player == null) {
                activeSessions.remove(session.controllerUuid);
                continue;
            }
            Vec3d vel = player.getVelocity();
            ActionFrame frame = new ActionFrame(
                    player.getX(), player.getY(), player.getZ(),
                    player.getYaw(), player.getPitch(), player.getHeadYaw(),
                    vel.x, vel.y, vel.z,
                    player.isSneaking(), player.isSprinting(), player.isSwimming(),
                    player.getInventory().getSelectedSlot(),
                    player.getMainHandStack(),
                    player.getOffHandStack()
            );

            if (player.handSwinging) {
                frame.swingHand = player.preferredHand != null ? player.preferredHand : Hand.MAIN_HAND;
            }

            PendingInteraction pi = pendingInteractions.remove(player.getUuid());
            if (pi != null) {
                frame.interactionType = pi.type;
                frame.interactionHand = pi.hand;
                frame.targetBlockPos = pi.blockPos;
                frame.targetDirection = pi.direction;
                frame.hitPos = pi.hitPos;
                if (frame.swingHand == null && pi.hand != null) {
                    frame.swingHand = pi.hand;
                }
            }

            session.frames.add(frame);

            // Sync timer to client every 5 ticks
            if (session.frames.size() % 5 == 0) {
                syncClient(player);
            }
        }

        // 2. Advance playback for all playing actors
        boolean stateChanged = false;
        for (ActorData data : actors.values()) {
            if (!data.playing || data.entity == null || data.frames.isEmpty()) continue;

            if (data.playbackIndex >= data.frames.size()) {
                if (data.loop) {
                    data.playbackIndex = 0;
                } else {
                    data.playing = false;
                    data.playbackIndex = 0;
                    stateChanged = true;
                    continue;
                }
            }

            ActionFrame frame = data.frames.get(data.playbackIndex);
            applyFrameToActor(data.entity, frame);
            data.playbackIndex++;
        }

        if (stateChanged) {
            syncAllClients(server);
        }
    }

    private void applyFrameToActor(ActorPlayerEntity actor, ActionFrame frame) {
        ServerWorld world = actor.getEntityWorld();

        // Update position, velocity, and rotation
        actor.setPosition(frame.x, frame.y, frame.z);
        actor.setVelocity(frame.vx, frame.vy, frame.vz);
        actor.setYaw(frame.yaw);
        actor.setPitch(frame.pitch);
        actor.setHeadYaw(frame.headYaw);
        actor.setBodyYaw(frame.yaw);

        actor.setSneaking(frame.sneaking);
        actor.setSprinting(frame.sprinting);
        actor.setSwimming(frame.swimming);

        // Update hotbar slot & held items
        if (actor.getInventory().getSelectedSlot() != frame.selectedSlot) {
            actor.getInventory().setSelectedSlot(frame.selectedSlot);
        }
        actor.setStackInHand(Hand.MAIN_HAND, frame.mainHandStack.copy());
        actor.setStackInHand(Hand.OFF_HAND, frame.offHandStack.copy());

        // Arm swing animation
        if (frame.swingHand != null) {
            actor.swingHand(frame.swingHand, true);
        }

        // Replay world interactions
        switch (frame.interactionType) {
            case USE_BLOCK -> {
                if (frame.targetBlockPos != null && frame.targetDirection != null) {
                    Vec3d hit = frame.hitPos != null ? frame.hitPos : Vec3d.ofCenter(frame.targetBlockPos);
                    Hand hand = frame.interactionHand != null ? frame.interactionHand : Hand.MAIN_HAND;
                    actor.interactionManager.interactBlock(
                            actor,
                            world,
                            actor.getStackInHand(hand),
                            hand,
                            new BlockHitResult(hit, frame.targetDirection, frame.targetBlockPos, false)
                    );
                }
            }
            case ATTACK_BLOCK -> {
                if (frame.targetBlockPos != null && !world.getBlockState(frame.targetBlockPos).isAir()) {
                    world.breakBlock(frame.targetBlockPos, true, actor);
                }
            }
            case USE_ITEM -> {
                Hand hand = frame.interactionHand != null ? frame.interactionHand : Hand.MAIN_HAND;
                actor.interactionManager.interactItem(actor, world, actor.getStackInHand(hand), hand);
            }
            case ATTACK_ENTITY -> {
                Vec3d eye = actor.getEyePos();
                Vec3d look = actor.getRotationVec(1.0F);
                Box searchBox = actor.getBoundingBox().stretch(look.multiply(4.0)).expand(1.0);
                Entity closest = null;
                double minDist = 16.0;
                for (Entity e : world.getOtherEntities(actor, searchBox, ent -> ent instanceof LivingEntity && ent.isAlive())) {
                    double dist = eye.squaredDistanceTo(e.getEntityPos());
                    if (dist < minDist) {
                        minDist = dist;
                        closest = e;
                    }
                }
                if (closest != null) {
                    actor.attack(closest);
                }
            }
            case NONE -> {
            }
        }
    }

    public void onActorDied(String name) {
        ActorData data = getActor(name);
        if (data != null) {
            data.playing = false;
            data.playbackIndex = 0;
        }
    }

    public void onPlayerDisconnect(ServerPlayerEntity player) {
        if (activeSessions.containsKey(player.getUuid())) {
            stopRecording(player);
        }
    }

    public void onServerStopping(MinecraftServer server) {
        for (RecordingSession session : new ArrayList<>(activeSessions.values())) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(session.controllerUuid);
            if (player != null) {
                session.restoreRealPlayer(player);
            }
        }
        activeSessions.clear();
        pendingInteractions.clear();
        for (ActorData data : new ArrayList<>(actors.values())) {
            despawnEntityOnly(server, data);
        }
        actors.clear();
    }

    public void syncAllClients(MinecraftServer server) {
        if (server == null) return;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (!(player instanceof ActorPlayerEntity)) {
                syncClient(player);
            }
        }
    }

    public void syncClient(ServerPlayerEntity player) {
        List<SyncActorsPayload.ActorSummary> summaries = new ArrayList<>();
        for (ActorData data : actors.values()) {
            double x = data.entity != null ? data.entity.getX() : data.x;
            double y = data.entity != null ? data.entity.getY() : data.y;
            double z = data.entity != null ? data.entity.getZ() : data.z;
            summaries.add(new SyncActorsPayload.ActorSummary(
                    data.name,
                    data.playing,
                    data.loop,
                    data.frames.size(),
                    x, y, z
            ));
        }

        RecordingSession session = activeSessions.get(player.getUuid());
        String recName = session != null ? session.actorName : "";
        int recTicks = session != null ? session.frames.size() : 0;

        ServerPlayNetworking.send(player, new SyncActorsPayload(
                summaries,
                recName,
                recTicks,
                autoPlayOnStop
        ));
    }
}
'''

out = Path("/mnt/data/ActorManager.java")
out.write_text(source, encoding="utf-8")
print(f"Created {out} ({len(source.splitlines())} lines)")
