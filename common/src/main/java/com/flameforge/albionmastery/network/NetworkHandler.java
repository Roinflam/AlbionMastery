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

/**
 * 网络包登记表和发包入口。登记、版本握手由平台实现管，各平台照 {@link #PACKETS} 登记。
 *
 * <p>数据流基本是单向的：服务端为唯一权威，客户端只接收专精数据用于界面显示。
 * C2S 包只有三种：切换特化（只带一个特化键，解锁条件与冷却全部由服务端重新校验）、
 * 要排行榜、要某个人的专精数据（后两种服务端会限流）。客户端说什么都不作数。
 *
 * <p>1.21.1：每个包有自己的负载 ID（{@code albionmastery:sync_mastery} 这种），不按登记顺序编号；
 * 全部包都不是可选的，对面没装、版本串不同都在握手时被拒。
 */
public final class NetworkHandler {

    /**
     * 协议版本，客户端与服务端不一致时拒绝连接。
     *
     * <p>版本 4 的配置快照增加法术范围保护开关，且升级经验曲线翻倍。
     * 版本 5 排行榜请求 / 回包加了搜索字段，新增罗盘管理操作包。
     * 版本 10 配置快照末尾加了每级段位经验，新增段位晋升包，排行榜排序多了段位。
     * 版本 11 特化改成 4 槽 + 分级：配置快照换成新的养成规则并加单件武器倍率，全量同步加特化等级 / 突破 / 退点冷却，
     * 新增升级 / 突破 / 重置请求，选特化的槽位放到 1～4。
     * 版本 12 接入铁枪（Iron's Arms 'n Artifice）：特化数值表末尾追加弹射、追踪、人物反冲、满膛首发、
     * 弹射后命中、改装件附带伤害六项，旧端读同步包会错位。
     * 版本 13 新增 Spell Engine、简易刀剑、卓越前线、Point Blank 四个来源的特化，特化数值表末尾追加技能伤害、技能冷却两项。
     * 版本 14 新增防具来源的特化，特化数值表末尾追加防具的十四项。
     * 版本 15 配置快照末尾加分阶段等级上限和专精之书经验，全量同步末尾加已解锁的阶段数。
     * 两端必须一起更新，避免旧客户端误读数据包或显示错误等级。
     *
     * <p>1.21.1 写成「基线.修订」：基线对齐 1.20.1 分支的协议号，两边一起改包格式时基线加一、修订归零；
     * 只有这个分支改包时只加修订。
     */
    public static final String PROTOCOL_VERSION = "15.0";

    // id 照 1.20.1 的包编号排，方便两边对照；1.21.1 线上认的是各包的负载 ID，新包追加在末尾
    public static final List<PacketDef<?>> PACKETS = List.of(
            toClient(0, S2CSyncMasteryPacket.TYPE, S2CSyncMasteryPacket::encode,
                    S2CSyncMasteryPacket::decode, S2CSyncMasteryPacket::handle),
            toClient(1, S2CUpdateMasteryPacket.TYPE, S2CUpdateMasteryPacket::encode,
                    S2CUpdateMasteryPacket::decode, S2CUpdateMasteryPacket::handle),
            toServer(2, C2SSelectSpecializationPacket.TYPE, C2SSelectSpecializationPacket::encode,
                    C2SSelectSpecializationPacket::decode, C2SSelectSpecializationPacket::handle),
            // 排行榜：两问两答，外加一条前三易主的通知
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
            // 罗盘里的管理按钮
            toServer(8, C2SAdminActionPacket.TYPE, C2SAdminActionPacket::encode,
                    C2SAdminActionPacket::decode, C2SAdminActionPacket::handle),
            // 段位晋升动画
            toClient(9, S2CMasteryRankUpPacket.TYPE, S2CMasteryRankUpPacket::encode,
                    S2CMasteryRankUpPacket::decode, S2CMasteryRankUpPacket::handle),
            // 特化升级 / 突破 / 重置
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

    /**
     * 向服务端发包，只能在客户端调用。
     *
     * @param message 网络包
     */
    public static void sendToServer(CustomPacketPayload message) {
        AmNet.get().sendToServer(message);
    }

    /**
     * 向指定玩家发包。对面收不了这个包（假人、没协商过）时平台直接跳过。
     *
     * @param player  目标玩家
     * @param message 网络包
     */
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
