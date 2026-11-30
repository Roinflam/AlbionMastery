package com.flameforge.albionmastery.platform.fabric;

import com.flameforge.albionmastery.AMIds;
import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.network.NetworkHandler;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;

import java.util.function.Consumer;

/**
 * 配置阶段的协议号核对。NeoForge 按登记的版本串自动核对，Fabric 没有这一步，没装本模组的客户端也进得来，
 * 所以服务端排一个配置任务：发自己的协议号，等客户端回同一个数才放行；没登记握手包（没装）或对不上就断开。
 */
public final class FabricHandshake {

    // 协议号只有几个字符，读的时候卡上限，畸形包不至于让服务端分配大缓冲
    private static final int MAX_PROTOCOL_LENGTH = 32;

    private static final StreamCodec<ByteBuf, String> PROTOCOL_CODEC = ByteBufCodecs.stringUtf8(MAX_PROTOCOL_LENGTH);

    private FabricHandshake() {
    }

    public record Hello(String protocol) implements CustomPacketPayload {

        public static final Type<Hello> TYPE = new Type<>(AMIds.of("handshake"));
        public static final StreamCodec<ByteBuf, Hello> CODEC = PROTOCOL_CODEC.map(Hello::new, Hello::protocol);

        @Override
        public Type<Hello> type() {
            return TYPE;
        }
    }

    public record Reply(String protocol) implements CustomPacketPayload {

        public static final Type<Reply> TYPE = new Type<>(AMIds.of("handshake_reply"));
        public static final StreamCodec<ByteBuf, Reply> CODEC = PROTOCOL_CODEC.map(Reply::new, Reply::protocol);

        @Override
        public Type<Reply> type() {
            return TYPE;
        }
    }

    record Task() implements ConfigurationTask {

        static final ConfigurationTask.Type TYPE = new ConfigurationTask.Type(AmMod.MOD_ID + ":handshake");

        @Override
        public void start(Consumer<Packet<?>> sender) {
            sender.accept(ServerConfigurationNetworking.createS2CPacket(new Hello(NetworkHandler.PROTOCOL_VERSION)));
        }

        @Override
        public ConfigurationTask.Type type() {
            return TYPE;
        }
    }

    /** 两端都要登记包类型，客户端入口另挂回包的处理器。 */
    static void register() {
        PayloadTypeRegistry.configurationS2C().register(Hello.TYPE, Hello.CODEC);
        PayloadTypeRegistry.configurationC2S().register(Reply.TYPE, Reply.CODEC);
        ServerConfigurationConnectionEvents.CONFIGURE.register(FabricHandshake::onConfigure);
        ServerConfigurationNetworking.registerGlobalReceiver(Reply.TYPE,
                (reply, context) -> onReply(reply, context.networkHandler()));
    }

    private static void onConfigure(ServerConfigurationPacketListenerImpl handler, MinecraftServer server) {
        // 单人游戏的房主是同一个进程，不用核对；局域网加入的照常核对
        if (server.isSingleplayerOwner(handler.getOwner())) {
            return;
        }
        if (!ServerConfigurationNetworking.canSend(handler, Hello.TYPE)) {
            AmMod.LOGGER.info("拒绝 {} 进服：客户端没有安装阿尔比恩专精", handler.getOwner().getName());
            handler.disconnect(Component.translatableWithFallback("albionmastery.net.not_installed",
                    "此服务器需要安装阿尔比恩专精（Albion Mastery）模组，请安装与服务器相同的版本后重新连接。\n"
                            + "This server requires the Albion Mastery mod. "
                            + "Install the same version as the server and reconnect."));
            return;
        }
        handler.addTask(new Task());
    }

    private static void onReply(Reply reply, ServerConfigurationPacketListenerImpl handler) {
        String server = NetworkHandler.PROTOCOL_VERSION;
        if (server.equals(reply.protocol())) {
            handler.completeTask(Task.TYPE);
            return;
        }
        AmMod.LOGGER.info("拒绝 {} 进服：客户端的阿尔比恩专精网络协议为 {}，服务器为 {}",
                handler.getOwner().getName(), reply.protocol(), server);
        handler.disconnect(Component.translatableWithFallback("albionmastery.net.protocol_mismatch",
                "本客户端的阿尔比恩专精与服务器版本不一致（网络协议：服务器 %1$s，客户端 %2$s），"
                        + "请安装与服务器相同的版本后重新连接。\n"
                        + "Albion Mastery version mismatch (network protocol: server %1$s, client %2$s). "
                        + "Install the same version as the server and reconnect.",
                server, reply.protocol()));
    }
}
