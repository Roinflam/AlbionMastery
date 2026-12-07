package com.flameforge.albionmastery.network;

import com.flameforge.albionmastery.AMIds;
import com.flameforge.albionmastery.platform.AmNet;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 网络包登记表和发包入口。通道、版本握手由平台实现管，各平台照 {@link #PACKETS} 登记。
 *
 * <p>数据流基本是单向的：服务端为唯一权威，客户端只接收专精数据用于界面显示。
 * C2S 包只有三种：切换特化（只带一个特化键，解锁条件与冷却全部由服务端重新校验）、
 * 要排行榜、要某个人的专精数据（后两种服务端会限流）。客户端说什么都不作数。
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
     */
    public static final String PROTOCOL_VERSION = "15";

    public static final ResourceLocation CHANNEL_ID = AMIds.of("main");

    // id 就是线上的包编号：新包一律追加在末尾，前面的顺序不动
    public static final List<PacketDef<?>> PACKETS = List.of(
            toClient(0, S2CSyncMasteryPacket.class, S2CSyncMasteryPacket::encode,
                    S2CSyncMasteryPacket::decode, S2CSyncMasteryPacket::handle),
            toClient(1, S2CUpdateMasteryPacket.class, S2CUpdateMasteryPacket::encode,
                    S2CUpdateMasteryPacket::decode, S2CUpdateMasteryPacket::handle),
            toServer(2, C2SSelectSpecializationPacket.class, C2SSelectSpecializationPacket::encode,
                    C2SSelectSpecializationPacket::decode, C2SSelectSpecializationPacket::handle),
            // 排行榜：两问两答，外加一条前三易主的通知
            toServer(3, C2SRequestLeaderboardPacket.class, C2SRequestLeaderboardPacket::encode,
                    C2SRequestLeaderboardPacket::decode, C2SRequestLeaderboardPacket::handle),
            toClient(4, S2CLeaderboardPacket.class, S2CLeaderboardPacket::encode,
                    S2CLeaderboardPacket::decode, S2CLeaderboardPacket::handle),
            toServer(5, C2SRequestPlayerMasteryPacket.class, C2SRequestPlayerMasteryPacket::encode,
                    C2SRequestPlayerMasteryPacket::decode, C2SRequestPlayerMasteryPacket::handle),
            toClient(6, S2CPlayerMasteryPacket.class, S2CPlayerMasteryPacket::encode,
                    S2CPlayerMasteryPacket::decode, S2CPlayerMasteryPacket::handle),
            toClient(7, S2CRankChangePacket.class, S2CRankChangePacket::encode,
                    S2CRankChangePacket::decode, S2CRankChangePacket::handle),
            // 罗盘里的管理按钮
            toServer(8, C2SAdminActionPacket.class, C2SAdminActionPacket::encode,
                    C2SAdminActionPacket::decode, C2SAdminActionPacket::handle),
            // 段位晋升动画
            toClient(9, S2CMasteryRankUpPacket.class, S2CMasteryRankUpPacket::encode,
                    S2CMasteryRankUpPacket::decode, S2CMasteryRankUpPacket::handle),
            // 特化升级 / 突破 / 重置
            toServer(10, C2SSpecProgressPacket.class, C2SSpecProgressPacket::encode,
                    C2SSpecProgressPacket::decode, C2SSpecProgressPacket::handle)
    );

    private static final Map<Class<?>, PacketDef<?>> BY_TYPE = new HashMap<>();

    static {
        for (int i = 0; i < PACKETS.size(); i++) {
            PacketDef<?> def = PACKETS.get(i);
            if (def.id() != i || BY_TYPE.put(def.type(), def) != null) {
                throw new IllegalStateException("Packet table broken at index " + i + ": " + def.type().getName());
            }
        }
    }

    private NetworkHandler() {
    }

    /**
     * 在模组构造阶段调用。平台实现第一次取用时建通道、照登记表登记，Forge 要求这一步在构造阶段做完。
     */
    public static void register() {
        AmNet.get();
    }

    public static PacketDef<?> of(Object message) {
        PacketDef<?> def = BY_TYPE.get(message.getClass());
        if (def == null) {
            throw new IllegalArgumentException("Not a registered packet: " + message.getClass().getName());
        }
        return def;
    }

    /**
     * 向服务端发包，只能在客户端调用。
     *
     * @param message 网络包
     */
    public static void sendToServer(Object message) {
        AmNet.get().sendToServer(message);
    }

    /**
     * 向指定玩家发包。
     *
     * @param player  目标玩家
     * @param message 网络包
     */
    public static void sendTo(ServerPlayer player, Object message) {
        AmNet.get().sendTo(player, message);
    }

    private static <T> PacketDef<T> toServer(int id, Class<T> type, BiConsumer<T, FriendlyByteBuf> encoder,
                                             Function<FriendlyByteBuf, T> decoder,
                                             BiConsumer<T, ServerPlayer> handler) {
        return new PacketDef<>(id, type, false, encoder, decoder, handler);
    }

    private static <T> PacketDef<T> toClient(int id, Class<T> type, BiConsumer<T, FriendlyByteBuf> encoder,
                                             Function<FriendlyByteBuf, T> decoder, Consumer<T> handler) {
        return new PacketDef<>(id, type, true, encoder, decoder, (message, sender) -> handler.accept(message));
    }
}
