package com.flameforge.albionmastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * 包登记表的一行。{@code id} 是 1.20.1 那边的包编号，只用来对照；处理体由平台在主线程上调，
 * 发往服务端的包传发包的玩家（取不到时为 null），发往客户端的包一律传 null。
 */
public record PacketDef<T extends CustomPacketPayload>(int id, CustomPacketPayload.Type<T> type, boolean toClient,
                                                       BiConsumer<T, FriendlyByteBuf> encoder,
                                                       Function<FriendlyByteBuf, T> decoder,
                                                       BiConsumer<T, ServerPlayer> handler) {

    public StreamCodec<FriendlyByteBuf, T> codec() {
        return StreamCodec.ofMember(this.encoder::accept, this.decoder::apply);
    }
}
