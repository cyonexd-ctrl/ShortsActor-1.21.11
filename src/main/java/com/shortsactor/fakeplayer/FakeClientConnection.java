package com.shortsactor.fakeplayer;

import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.DisconnectionInfo;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.packet.Packet;
import org.jetbrains.annotations.Nullable;

import java.net.InetSocketAddress;
import java.net.SocketAddress;

/**
 * Virtual ClientConnection backed by a Netty EmbeddedChannel so fake players
 * can be registered in PlayerManager without a real network socket.
 */
public class FakeClientConnection extends ClientConnection {

    private final EmbeddedChannel fakeChannel;
    private boolean open = true;

    public FakeClientConnection(NetworkSide side) {
        super(side);
        this.fakeChannel = new EmbeddedChannel();
    }

    @Override
    public boolean isOpen() {
        return open;
    }

    @Override
    public boolean isLocal() {
        return true;
    }

    @Override
    public SocketAddress getAddress() {
        return new InetSocketAddress("127.0.0.1", 0);
    }

    @Override
    public String getAddressAsString(boolean logIps) {
        return "127.0.0.1";
    }

    @Override
    public void send(Packet<?> packet) {
        // No-op: fake players do not need outbound network packets
    }

    @Override
    public void send(Packet<?> packet, @Nullable ChannelFutureListener listener, boolean flush) {
        // No-op
    }

    @Override
    public void tick() {
        // No-op: avoid channel timeout or packet flushing
    }

    @Override
    public void disconnect(DisconnectionInfo disconnectionInfo) {
        this.open = false;
        this.fakeChannel.close();
    }

    @Override
    public void handleDisconnection() {
        this.open = false;
    }
}
