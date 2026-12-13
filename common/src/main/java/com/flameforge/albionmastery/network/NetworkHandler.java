package com.flameforge.albionmastery.network;

import com.flameforge.albionmastery.platform.AmNet;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

// 数据流基本是单向的：服务端为唯一权威，客户端只接收专精数据用于界面显示；C2S 包只有切换特化、要排行榜、要某个人的专精数据三种，服务端全部重新校验或限流，客户端说什么都不作数。
// 每个包有自己的负载 ID，不按登记顺序编号；全部包都不是可选的，对面没装、版本串不同都在握手时被拒。
public final class NetworkHandler {

    // 协议版本，两端不一致时拒绝连接；改包格式（增删字段、配置快照和特化数值表末尾追加项）时要加版本，旧端读同步包会错位。
    // 1.21.1 写成「基线.修订」：基线对齐 1.20.1 分支的协议号，两边一起改包格式时基线加一、修订归零；只有这个分支改包时只加修订。
    public static final String PROTOCOL_VERSION = "15.0";

    // id 照 1.20.1 的包编号排，方便两边对照；1.21.1 实际按各包的负载 ID 识别，新包追加在末尾
    public static final List<PacketDef<?>> PACKETS = List.of(
            toClient(0, S2CSyncMasteryPacket.TYPE, S2CSyncMasteryPacket::encode,
                    S2CSyncMasteryPacket::decode, S2CSyncMasteryPacket::handle),
            toClient(1, S2CUpdateMasteryPacket.TYPE, S2CUpdateMasteryPacket::encode,
                    S2CUpdateMasteryPacket::decode, S2CUpdateMasteryPacket::handle),
            toServer(2, C2SSelectSpecializationPacket.TYPE, C2SSelectSpecializationPacket::encode,
                    C2SSelectSpecializationPacket::decode, C2SSelectSpecializationPacket::handle),
            toServer(3, C2SRequestLeaderboardPacket.TYPE, C2SRequestLeaderboardPacket::encode,
                    C2SRequestLeaderboardPacket::decode, C2SRequestLeaderboardPacket::handle),
            toClient(4, S2CLeaderboardPacket.TYPE, S2CLeaderboardPacket::encode,
                    S2CLeaderboardPacket::decode, S2CLeaderboardPacket::handle),
            toServer(5, C2SRequestPlayerMasteryPacket.TYPE, C2SRequestPlayerMasteryPacket::encode,
                    C2SRequestPlayerMasteryPacket::decode, C2SRequestPlayerMasteryPacket::handle),
            toClient(6, S2CPlayerMasteryPacket.TYPE, S2CPlayerMasteryPacket::encode,
                    S2CPlayerMasteryPacket::decode, S2CPlayerMasteryPacket::handle),
            toClient(7, S2CRankChangePacket.TYPE, S2CRankChangePacket::encode,
                    S2CRankChangePacket::decode, S2CRankChangePacket::handle),
            toServer(8, C2SAdminActionPacket.TYPE, C2SAdminActionPacket::encode,
                    C2SAdminActionPacket::decode, C2SAdminActionPacket::handle),
            toClient(9, S2CMasteryRankUpPacket.TYPE, S2CMasteryRankUpPacket::encode,
                    S2CMasteryRankUpPacket::decode, S2CMasteryRankUpPacket::handle),
            toServer(10, C2SSpecProgressPacket.TYPE, C2SSpecProgressPacket::encode,
                    C2SSpecProgressPacket::decode, C2SSpecProgressPacket::handle)
    );

    static {
        Set<ResourceLocation> seen = new HashSet<>();
        for (int i = 0; i < PACKETS.size(); i++) {
            PacketDef<?> def = PACKETS.get(i);
            if (def.id() != i || !seen.add(def.type().id())) {
                throw new IllegalStateException("Packet table broken at index " + i + ": " + def.type().id());
            }
        }
    }

    private NetworkHandler() {
    }

    public static void sendToServer(CustomPacketPayload message) {
        AmNet.get().sendToServer(message);
    }

    // 对面收不了这个包（假人、没协商过）时平台直接跳过
    public static void sendTo(ServerPlayer player, CustomPacketPayload message) {
        AmNet.get().sendTo(player, message);
    }

    private static <T extends CustomPacketPayload> PacketDef<T> toServer(
            int id, CustomPacketPayload.Type<T> type, BiConsumer<T, FriendlyByteBuf> encoder,
            Function<FriendlyByteBuf, T> decoder, BiConsumer<T, ServerPlayer> handler) {
        return new PacketDef<>(id, type, false, encoder, decoder, handler);
    }

    private static <T extends CustomPacketPayload> PacketDef<T> toClient(
            int id, CustomPacketPayload.Type<T> type, BiConsumer<T, FriendlyByteBuf> encoder,
            Function<FriendlyByteBuf, T> decoder, Consumer<T> handler) {
        return new PacketDef<>(id, type, true, encoder, decoder, (message, sender) -> handler.accept(message));
    }
}
