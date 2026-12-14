package com.shortsactor.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Client-to-server payload for all GUI and keybind actions.
 */
public record ActorActionPayload(Action action, String actorName, boolean flag) implements CustomPayload {

    public enum Action {
        SPAWN,
        REMOVE,
        START_RECORDING,
        STOP_RECORDING,
        PLAY,
        STOP,
        TOGGLE_LOOP,
        TELEPORT_HERE,
        PLAY_ALL,
        STOP_ALL,
        SET_AUTO_PLAY,
        REQUEST_SYNC
    }

    public static final CustomPayload.Id<ActorActionPayload> ID =
            new CustomPayload.Id<>(Identifier.of("shortsactor", "actor_action"));

    public static final PacketCodec<RegistryByteBuf, ActorActionPayload> CODEC = PacketCodec.of(
            (value, buf) -> {
                buf.writeEnumConstant(value.action());
                buf.writeString(value.actorName(), 64);
                buf.writeBoolean(value.flag());
            },
            buf -> new ActorActionPayload(
                    buf.readEnumConstant(Action.class),
                    buf.readString(64),
                    buf.readBoolean()
            )
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
