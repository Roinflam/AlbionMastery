package com.flameforge.albionmastery.network;

import com.flameforge.albionmastery.AMIds;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.leaderboard.LeaderboardPeriod;
import com.flameforge.albionmastery.leaderboard.LeaderboardSort;
import com.flameforge.albionmastery.leaderboard.MasteryLeaderboard;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import javax.annotation.Nullable;

// 返回多少行、多久能请求一次全由服务端配置说了算，客户端发得再勤也只会被限流丢掉。
public class C2SRequestLeaderboardPacket implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<C2SRequestLeaderboardPacket> TYPE =
            new CustomPacketPayload.Type<>(AMIds.of("request_leaderboard"));

    // 玩家名最多 16 个字符，完整的 UUID 是 36 个
    public static final int MAX_QUERY = 36;

    private final int periodOrdinal;

    private final int sortOrdinal;

    private final String query;

    public C2SRequestLeaderboardPacket(LeaderboardPeriod period, LeaderboardSort sort, String query) {
        this(period.ordinal(), sort.ordinal(), query);
    }

    private C2SRequestLeaderboardPacket(int periodOrdinal, int sortOrdinal, String query) {
        this.periodOrdinal = periodOrdinal;
        this.sortOrdinal = sortOrdinal;
        this.query = clip(query);
    }

    // 写包时超长会直接抛异常，得在这里先截。
    private static String clip(String query) {
        String trimmed = query == null ? "" : query.trim();
        return trimmed.length() > MAX_QUERY ? trimmed.substring(0, MAX_QUERY) : trimmed;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(this.periodOrdinal);
        buf.writeVarInt(this.sortOrdinal);
        buf.writeUtf(this.query, MAX_QUERY);
    }

    public static C2SRequestLeaderboardPacket decode(FriendlyByteBuf buf) {
        return new C2SRequestLeaderboardPacket(buf.readVarInt(), buf.readVarInt(), buf.readUtf(MAX_QUERY));
    }

    public static void handle(C2SRequestLeaderboardPacket packet, @Nullable ServerPlayer player) {
        if (player == null) {
            return;
        }
        MinecraftServer server = player.serverLevel().getServer();
        if (!MasteryConfig.COMMON.leaderboardEnable.get()) {
            NetworkHandler.sendTo(player, S2CLeaderboardPacket.disabled());
            return;
        }
        LeaderboardPeriod period = LeaderboardPeriod.byOrdinal(packet.periodOrdinal);
        LeaderboardSort sort = LeaderboardSort.byOrdinal(packet.sortOrdinal);
        // 日 / 周 / 月榜只有专用服务端才开：单人和局域网的世界一天开几次、开多久都说不准，「今天涨了多少」没有意义。
        // 客户端按回包里的标记把那排按钮藏起来
        boolean periodsEnabled = server.isDedicatedServer();
        if (!periodsEnabled) {
            period = LeaderboardPeriod.ALL;
        }
        // 段位只在总榜有意义（增量榜里的等级之和是差值，换算成段位会误导）；客户端不会这么请求，这里只是兜底
        if (!sort.supports(period)) {
            sort = LeaderboardSort.defaultFor(period);
        }
        MasteryLeaderboard board = MasteryLeaderboard.get(server);
        long cooldownMs = MasteryConfig.COMMON.leaderboardRequestCooldownSeconds.get() * 1000L;
        if (!board.tryAcquireRequest(player.getUUID(), MasteryLeaderboard.REQUEST_LIST, cooldownMs)) {
            NetworkHandler.sendTo(player, S2CLeaderboardPacket.tooFast());
            return;
        }
        // 先把请求者自己刷一遍：他刚打完的那波经验还没到定时刷新，不然看到的是几十秒前的自己
        board.update(player);
        MasteryLeaderboard.Result result = board.query(server, period, sort,
                MasteryConfig.COMMON.leaderboardTopCount.get(), player.getUUID(), packet.query);
        NetworkHandler.sendTo(player, S2CLeaderboardPacket.ok(result, periodsEnabled));
    }

    @Override
    public CustomPacketPayload.Type<C2SRequestLeaderboardPacket> type() {
        return TYPE;
    }
}
