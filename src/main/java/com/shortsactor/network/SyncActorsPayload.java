package com.shortsactor.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Server-to-client payload syncing all fake players, their status,
 * and whether the receiving player is currently in POV recording mode.
 */
public record SyncActorsPayload(
        List<ActorSummary> actors,
        String recordingActorName,
        int recordingTicks,
        boolean autoPlayOnStop
) implements CustomPayload {

    public record ActorSummary(
            String name,
            boolean playing,
            boolean looping,
            int frameCount,
            double x,
            double y,
            double z
    ) {
    }

    public static final CustomPayload.Id<SyncActorsPayload> ID =
            new CustomPayload.Id<>(Identifier.of("shortsactor", "sync_actors"));

    public static final PacketCodec<RegistryByteBuf, SyncActorsPayload> CODEC = PacketCodec.of(
            (value, buf) -> {
                buf.writeVarInt(value.actors().size());
                for (ActorSummary a : value.actors()) {
                    buf.writeString(a.name(), 32);
                    buf.writeBoolean(a.playing());
                    buf.writeBoolean(a.looping());
                    buf.writeVarInt(a.frameCount());
                    buf.writeDouble(a.x());
                    buf.writeDouble(a.y());
                    buf.writeDouble(a.z());
                }
                buf.writeString(value.recordingActorName(), 32);
                buf.writeVarInt(value.recordingTicks());
                buf.writeBoolean(value.autoPlayOnStop());
            },
            buf -> {
                int count = buf.readVarInt();
                List<ActorSummary> list = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    list.add(new ActorSummary(
                            buf.readString(32),
                            buf.readBoolean(),
                            buf.readBoolean(),
                            buf.readVarInt(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readDouble()
                    ));
                }
                String recName = buf.readString(32);
                int recTicks = buf.readVarInt();
                boolean autoPlay = buf.readBoolean();
                return new SyncActorsPayload(list, recName, recTicks, autoPlay);
            }
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
