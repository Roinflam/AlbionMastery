package com.flameforge.albionmastery.platform.fabric;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.network.NetworkHandler;
import com.flameforge.albionmastery.network.PacketDef;
import com.flameforge.albionmastery.network.S2CPlayerMasteryPacket;
import com.flameforge.albionmastery.network.S2CSyncMasteryPacket;
import com.flameforge.albionmastery.platform.AmNet;
import com.flameforge.albionmastery.platform.fabric.client.FabricAmNetClient;
import io.netty.buffer.Unpooled;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * 和 NeoForge 一样按负载类型登记 {@link NetworkHandler#PACKETS} 里的 11 个包，编码相同。
 * 版本核对在配置阶段做，见 {@link FabricHandshake}。
 */
public final class FabricAmNet implements AmNet {

    // ClientboundCustomPayloadPacket 的上限，超了编码时直接抛异常断线；Fabric 不替大包分片
    private static final int MAX_S2C_PAYLOAD = 1048576;

    public FabricAmNet() {
        for (PacketDef<?> def : NetworkHandler.PACKETS) {
            register(def);
        }
        FabricHandshake.register();
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) {
            FabricAmNetClient.register();
        }
    }

    private static <T extends CustomPacketPayload> void register(PacketDef<T> def) {
        if (def.toClient()) {
            PayloadTypeRegistry.playS2C().register(def.type(), def.codec());
            return;
        }
        PayloadTypeRegistry.playC2S().register(def.type(), def.codec());
        // Fabric 在服务端主线程上调游戏阶段的处理器
        ServerPlayNetworking.registerGlobalReceiver(def.type(),
                (payload, context) -> def.handler().accept(payload, context.player()));
    }

    @Override
    public void sendToServer(Object message) {
        FabricAmNetClient.send((CustomPacketPayload) message);
    }

    @Override
    public void sendTo(ServerPlayer player, Object message) {
        // 别的模组的假玩家没有网络连接
        if (player instanceof FakePlayer || player.connection == null) {
            return;
        }
        CustomPacketPayload payload = (CustomPacketPayload) message;
        if (!ServerPlayNetworking.canSend(player, payload.type())) {
            return;
        }
        int size = encodedSize(payload);
        if (size > MAX_S2C_PAYLOAD) {
            AmMod.LOGGER.error("发给 {} 的 {} 有 {} 字节，超过单个网络包 {} 字节的上限，未发送",
                    player.getGameProfile().getName(), payload.getClass().getSimpleName(), size, MAX_S2C_PAYLOAD);
            return;
        }
        ServerPlayNetworking.send(player, payload);
    }

    // 只有全量同步和查看他人专精两种包会大，其余的直接放行，免得每个小包都多编一遍
    private static int encodedSize(CustomPacketPayload payload) {
        if (!(payload instanceof S2CSyncMasteryPacket)
                && !(payload instanceof S2CPlayerMasteryPacket)) {
            return 0;
        }
        PacketDef<?> def = find(payload.type());
        if (def == null) {
            return 0;
        }
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            encodeAny(def, payload, buf);
            return buf.readableBytes();
        } finally {
            buf.release();
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends CustomPacketPayload> void encodeAny(PacketDef<T> def, CustomPacketPayload payload,
                                                                  FriendlyByteBuf buf) {
        def.encoder().accept((T) payload, buf);
    }

    private static PacketDef<?> find(CustomPacketPayload.Type<?> type) {
        for (PacketDef<?> def : NetworkHandler.PACKETS) {
            if (def.type() == type) {
                return def;
            }
        }
        return null;
    }
}
