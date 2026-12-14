package com.shortsactor.fakeplayer;

import com.mojang.authlib.GameProfile;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.network.packet.c2s.common.SyncedClientOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

/**
 * A real ServerPlayerEntity that behaves like a normal Minecraft player
 * (physics, gravity, collisions, held items, animations, mob targeting, redstone triggers).
 */
public class ActorPlayerEntity extends ServerPlayerEntity {

    public ActorPlayerEntity(
            MinecraftServer server,
            ServerWorld world,
            GameProfile profile,
            SyncedClientOptions clientOptions
    ) {
        super(server, world, profile, clientOptions);
    }

    @Override
    public void tick() {
        // Allow normal ServerPlayerEntity tick + playerTick for movement, hand swing, and physics
        super.tick();
        if (!this.isRemoved() && this.isAlive()) {
            this.playerTick();
        }
    }

    @Override
    public void onDeath(DamageSource damageSource) {
        super.onDeath(damageSource);
        // If killed in survival, notify ActorManager to safely clean up or stop playback
        ActorManager.getInstance().onActorDied(this.getName().getString());
    }
}
