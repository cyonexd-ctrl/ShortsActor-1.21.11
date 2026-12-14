package com.shortsactor.recording;

import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Holds the real player's saved POV state (position, rotation, gamemode, inventory)
 * while they are possessing and recording a fake player, plus the recorded frames.
 */
public class RecordingSession {

    public final UUID controllerUuid;
    public final String actorName;

    // Saved personal POV state of the real player
    public final ServerWorld savedWorld;
    public final double savedX;
    public final double savedY;
    public final double savedZ;
    public final float savedYaw;
    public final float savedPitch;
    public final GameMode savedGameMode;
    public final int savedSelectedSlot;
    public final List<ItemStack> savedInventory;

    // Recorded frames for the fake player
    public final List<ActionFrame> frames = new ArrayList<>();

    public RecordingSession(ServerPlayerEntity realPlayer, String actorName) {
        this.controllerUuid = realPlayer.getUuid();
        this.actorName = actorName;
        this.savedWorld = realPlayer.getEntityWorld();
        this.savedX = realPlayer.getX();
        this.savedY = realPlayer.getY();
        this.savedZ = realPlayer.getZ();
        this.savedYaw = realPlayer.getYaw();
        this.savedPitch = realPlayer.getPitch();
        this.savedGameMode = realPlayer.interactionManager.getGameMode();
        this.savedSelectedSlot = realPlayer.getInventory().getSelectedSlot();

        int invSize = realPlayer.getInventory().size();
        this.savedInventory = new ArrayList<>(invSize);
        for (int i = 0; i < invSize; i++) {
            this.savedInventory.add(realPlayer.getInventory().getStack(i).copy());
        }
    }

    public void restoreRealPlayer(ServerPlayerEntity realPlayer) {
        int invSize = Math.min(realPlayer.getInventory().size(), savedInventory.size());
        for (int i = 0; i < invSize; i++) {
            realPlayer.getInventory().setStack(i, savedInventory.get(i).copy());
        }
        realPlayer.getInventory().setSelectedSlot(savedSelectedSlot);
        realPlayer.currentScreenHandler.sendContentUpdates();

        if (realPlayer.interactionManager.getGameMode() != savedGameMode) {
            realPlayer.changeGameMode(savedGameMode);
        }

        realPlayer.teleport(
                savedWorld,
                savedX,
                savedY,
                savedZ,
                java.util.Set.of(),
                savedYaw,
                savedPitch,
                false
        );
        realPlayer.setHeadYaw(savedYaw);
        realPlayer.setVelocity(0, 0, 0);
        realPlayer.velocityDirty = true;
    }
}
