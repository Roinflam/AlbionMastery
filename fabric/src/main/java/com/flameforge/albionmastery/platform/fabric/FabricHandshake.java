package com.flameforge.albionmastery.platform.fabric;

import com.flameforge.albionmastery.AMIds;
import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.mixin.fabric.ServerLoginPacketListenerAccessor;
import com.flameforge.albionmastery.network.NetworkHandler;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerLoginConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerLoginNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 登录阶段的协议号核对。Forge 在握手时按频道的协议号自动核对，Fabric 没有这一步，没装本模组的客户端也进得来，
 * 所以服务端发一次登录查询，客户端回自己的协议号；没听懂（没装）或对不上就断开。
 */
public final class FabricHandshake {

    public static final ResourceLocation CHANNEL = AMIds.of("handshake");

    // 协议号只有几个字符，读的时候卡上限，畸形包不至于让服务端分配大缓冲
    private static final int MAX_PROTOCOL_LENGTH = 32;

    // 网络线程写、服务端线程取
    private static final Map<ServerLoginPacketListenerImpl, Component> REJECTED =
            Collections.synchronizedMap(new WeakHashMap<>());

    private FabricHandshake() {
    }

    public static FriendlyByteBuf currentProtocol() {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeUtf(NetworkHandler.PROTOCOL_VERSION, MAX_PROTOCOL_LENGTH);
        return buf;
    }

    static void registerServer() {
        ServerLoginConnectionEvents.QUERY_START.register((handler, server, sender, synchronizer) -> {
            // 单人游戏的房主走内存连接，同一个进程，不用核对；局域网加入的照常核对
            if (((ServerLoginPacketListenerAccessor) handler).albionmastery$connection().isMemoryConnection()) {
                return;
            }
            sender.sendPacket(CHANNEL, currentProtocol());
        });
        ServerLoginNetworking.registerGlobalReceiver(CHANNEL,
                (server, handler, understood, buf, synchronizer, responseSender) -> {
                    Component reason = check(handler, understood, buf);
                    if (reason != null) {
                        // 不能当场断开：客户端对 Fabric API 那几个查询的回音是异步发的，晚到的回音撞上已关的连接，
                        // 对端回 RST，客户端还没读的断开包跟着被丢掉，只显示「连接中断」。等全部查询答完再踢
                        REJECTED.put(handler, reason);
                    }
                });
    }

    @Nullable
    public static Component takeRejection(ServerLoginPacketListenerImpl handler) {
        return REJECTED.remove(handler);
    }

    /** 网络线程上调，只读回包。返回 null 是放行，否则是断开的原因。 */
    @Nullable
    private static Component check(ServerLoginPacketListenerImpl handler, boolean understood, FriendlyByteBuf buf) {
        String server = NetworkHandler.PROTOCOL_VERSION;
        if (!understood) {
            AmMod.LOGGER.info("拒绝 {} 进服：客户端没有安装阿尔比恩专精", handler.getUserName());
            // 对方没装本模组，没有语言文件，只能直接给字面文字
            return Component.literal("此服务器需要安装阿尔比恩专精（Albion Mastery）模组，请安装与服务器相同的版本后重新连接。"
                    + " This server requires the Albion Mastery mod. Install the same version as the server and reconnect.");
        }
        String client;
        try {
            client = buf.readUtf(MAX_PROTOCOL_LENGTH);
        } catch (RuntimeException e) {
            client = "?";
        }
        if (server.equals(client)) {
            return null;
        }
        AmMod.LOGGER.info("拒绝 {} 进服：客户端的阿尔比恩专精网络协议为 {}，服务器为 {}",
                handler.getUserName(), client, server);
        return Component.translatableWithFallback("albionmastery.net.protocol_mismatch",
                "本客户端的阿尔比恩专精与服务器版本不一致（网络协议：服务器 %1$s，客户端 %2$s），"
                        + "请安装与服务器相同的版本后重新连接。 "
                        + "Albion Mastery version mismatch (network protocol: server %1$s, client %2$s). "
                        + "Install the same version as the server and reconnect.",
                server, client);
    }
}
