package dev.ryanhcode.sable.network.udp;

import io.netty.channel.Channel;
import io.netty.channel.epoll.EpollDatagramChannel;
import io.netty.channel.epoll.EpollSocketChannel;
import io.netty.channel.kqueue.KQueueDatagramChannel;
import io.netty.channel.kqueue.KQueueSocketChannel;
import io.netty.channel.socket.nio.NioDatagramChannel;
import net.minecraft.server.network.EventLoopGroupHolder;

public final class SableUDPTransport {
    private SableUDPTransport() {}

    public static Class<? extends Channel> datagramChannel(final EventLoopGroupHolder transport) {
        final Class<? extends Channel> tcp = transport.channelCls();
        if (tcp == EpollSocketChannel.class) {
            return EpollDatagramChannel.class;
        }
        if (tcp == KQueueSocketChannel.class) {
            return KQueueDatagramChannel.class;
        }
        return NioDatagramChannel.class;
    }
}
