package com.flameforge.albionmastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * 包登记表的一行。{@code id} 是线上的包编号；处理体由平台切到主线程后调，
 * 发往服务端的包传发包的玩家（取不到时为 null），发往客户端的包一律传 null。
 */
public record PacketDef<T>(int id, Class<T> type, boolean toClient,
                           BiConsumer<T, FriendlyByteBuf> encoder, Function<FriendlyByteBuf, T> decoder,
                           BiConsumer<T, ServerPlayer> handler) {

    public void encodeAny(Object message, FriendlyByteBuf buf) {
        this.encoder.accept(this.type.cast(message), buf);
    }

    public void handleAny(Object message, @Nullable ServerPlayer sender) {
        this.handler.accept(this.type.cast(message), sender);
    }
}
