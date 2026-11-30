package com.flameforge.albionmastery.platform.fabric;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.network.NetworkHandler;
import com.flameforge.albionmastery.network.PacketDef;
import com.flameforge.albionmastery.platform.AmNet;
import com.flameforge.albionmastery.platform.fabric.client.FabricAmNetClient;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 频道 {@code albionmastery:main}，负载是「包编号字节 + 包体」，和 Forge 的 SimpleChannel 逐字节相同。
 * 版本核对在登录阶段做，见 {@link FabricHandshake}。
 */
public final class FabricAmNet implements AmNet {

    // ClientboundCustomPayloadPacket 构造时超过这个数直接抛异常；Forge 会替大包分片，Fabric 不会
    private static final int MAX_S2C_PAYLOAD = 1048576;

    private static final List<PacketDef<?>> TABLE = NetworkHandler.PACKETS;

    public FabricAmNet() {
        ServerPlayNetworking.registerGlobalReceiver(NetworkHandler.CHANNEL_ID, (server, player, handler, buf, sender) -> {
            PacketDef<?> def = lookup(buf.readUnsignedByte(), false);
            if (def == null) {
                return;
            }
            // 回调返回后缓冲就释放了，在网络线程上先解完，处理体回主线程
            Object message = def.decoder().apply(buf);
            server.execute(() -> def.handleAny(message, player));
        });
        FabricHandshake.registerServer();
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) {
            FabricAmNetClient.register();
        }
    }

    @Nullable
    public static PacketDef<?> lookup(int id, boolean toClient) {
        if (id >= TABLE.size() || TABLE.get(id).toClient() != toClient) {
            AmMod.LOGGER.warn("收到无法识别的网络包：编号 {}，方向 {}，已丢弃", id, toClient ? "发往客户端" : "发往服务端");
            return null;
        }
        return TABLE.get(id);
    }

    public static FriendlyByteBuf encode(Object message) {
        PacketDef<?> def = NetworkHandler.of(message);
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeByte(def.id());
        def.encodeAny(message, buf);
        return buf;
    }

    @Override
    public void sendToServer(Object message) {
        FabricAmNetClient.send(message);
    }

    @Override
    public void sendTo(ServerPlayer player, Object message) {
        // 别的模组的假玩家没有网络连接
        if (player instanceof FakePlayer || player.connection == null) {
            return;
        }
        FriendlyByteBuf buf = encode(message);
        if (buf.readableBytes() > MAX_S2C_PAYLOAD) {
            AmMod.LOGGER.error("发给 {} 的 {} 有 {} 字节，超过单个网络包 {} 字节的上限，未发送",
                    player.getGameProfile().getName(), message.getClass().getSimpleName(), buf.readableBytes(),
                    MAX_S2C_PAYLOAD);
            buf.release();
            return;
        }
        ServerPlayNetworking.send(player, NetworkHandler.CHANNEL_ID, buf);
    }
}
