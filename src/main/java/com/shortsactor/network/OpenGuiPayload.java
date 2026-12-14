package com.shortsactor.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Server-to-client payload instructing the client to open the Fake Player Studio GUI
 * (triggered by /fp gui or /fakeplayer gui).
 */
public record OpenGuiPayload() implements CustomPayload {

    public static final CustomPayload.Id<OpenGuiPayload> ID =
            new CustomPayload.Id<>(Identifier.of("shortsactor", "open_gui"));

    public static final PacketCodec<RegistryByteBuf, OpenGuiPayload> CODEC =
            PacketCodec.unit(new OpenGuiPayload());

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
