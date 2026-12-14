package com.shortsactor.fakeplayer;

import net.minecraft.network.ClientConnection;
import net.minecraft.network.DisconnectionInfo;
import net.minecraft.network.packet.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ConnectedClientData;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * Virtual ServerPlayNetworkHandler that keeps fake players online indefinitely
 * without keep-alive timeouts or sending real network packets.
 */
public class FakeServerPlayNetworkHandler extends ServerPlayNetworkHandler {

    public FakeServerPlayNetworkHandler(
            MinecraftServer server,
            ClientConnection connection,
            ServerPlayerEntity player,
            ConnectedClientData clientData
    ) {
        super(server, connection, player, clientData);
    }

    @Override
    public void tick() {
        // Do not call super.tick() so keep-alive / idle kick timers never trigger.
        // ActorPlayerEntity handles its own entity & player tick.
    }

    @Override
    public void sendPacket(Packet<?> packet) {
        // No-op: fake players don't receive clientbound packets
    }

    @Override
    public void disconnect(Text reason) {
        // Cleanly ignored unless explicitly removed by ActorManager
    }

    @Override
    public void disconnect(DisconnectionInfo disconnectionInfo) {
        // Cleanly ignored unless explicitly removed by ActorManager
    }
}
