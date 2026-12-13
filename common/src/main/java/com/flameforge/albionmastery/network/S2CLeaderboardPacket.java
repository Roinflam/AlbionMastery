package com.flameforge.albionmastery.network;

import com.flameforge.albionmastery.AMIds;
import com.flameforge.albionmastery.leaderboard.LeaderboardPeriod;
import com.flameforge.albionmastery.leaderboard.LeaderboardRow;
import com.flameforge.albionmastery.leaderboard.LeaderboardSort;
import com.flameforge.albionmastery.leaderboard.MasteryLeaderboard;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

// 没开排行榜或请求太频繁时只带一个状态，客户端靠它显示提示，不会一直停在「加载中」
public class S2CLeaderboardPacket implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<S2CLeaderboardPacket> TYPE =
            new CustomPacketPayload.Type<>(AMIds.of("leaderboard"));

    // 只用来挡异常包，和配置 topCount 的上限一致
    private static final int MAX_ROWS = 500;

    public enum Status {
        OK,
        DISABLED,
        TOO_FAST
    }

    private final Status status;
    private final boolean periodsEnabled;
    private final LeaderboardPeriod period;
    private final LeaderboardSort sort;
    private final List<LeaderboardRow> rows;
    // null 表示名次就是下标 + 1，只有搜索时才带
    @Nullable
    private final int[] ranks;
    private final int selfRank;
    @Nullable
    private final LeaderboardRow selfRow;
    private final int total;
    private final String query;
    private final int matched;

    private S2CLeaderboardPacket(Status status, boolean periodsEnabled, LeaderboardPeriod period,
                                 LeaderboardSort sort, List<LeaderboardRow> rows, @Nullable int[] ranks,
                                 int selfRank, @Nullable LeaderboardRow selfRow, int total,
                                 String query, int matched) {
        this.status = status;
        this.periodsEnabled = periodsEnabled;
        this.period = period;
        this.sort = sort;
        this.rows = rows;
        this.ranks = ranks;
        this.selfRank = selfRank;
        this.selfRow = selfRow;
        this.total = total;
        this.query = query;
        this.matched = matched;
    }

    public static S2CLeaderboardPacket ok(MasteryLeaderboard.Result result, boolean periodsEnabled) {
        return new S2CLeaderboardPacket(Status.OK, periodsEnabled, result.period(), result.sort(),
                result.rows(), result.ranks(), result.selfRank(), result.selfRow(), result.total(),
                result.query(), result.matched());
    }

    public static S2CLeaderboardPacket disabled() {
        return new S2CLeaderboardPacket(Status.DISABLED, false, LeaderboardPeriod.ALL,
                LeaderboardSort.MAXED, List.of(), null, 0, null, 0, "", 0);
    }

    public static S2CLeaderboardPacket tooFast() {
        return new S2CLeaderboardPacket(Status.TOO_FAST, false, LeaderboardPeriod.ALL,
                LeaderboardSort.MAXED, List.of(), null, 0, null, 0, "", 0);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeEnum(this.status);
        buf.writeBoolean(this.periodsEnabled);
        buf.writeEnum(this.period);
        buf.writeEnum(this.sort);
        buf.writeVarInt(this.rows.size());
        for (LeaderboardRow row : this.rows) {
            row.write(buf);
        }
        buf.writeVarInt(this.selfRank);
        buf.writeBoolean(this.selfRow != null);
        if (this.selfRow != null) {
            this.selfRow.write(buf);
        }
        buf.writeVarInt(this.total);
        buf.writeUtf(this.query, C2SRequestLeaderboardPacket.MAX_QUERY);
        buf.writeVarInt(this.matched);
        buf.writeBoolean(this.ranks != null);
        if (this.ranks != null) {
            // 和 rows 一一对应，长度不用单独写
            for (int rank : this.ranks) {
                buf.writeVarInt(rank);
            }
        }
    }

    public static S2CLeaderboardPacket decode(FriendlyByteBuf buf) {
        Status status = buf.readEnum(Status.class);
        boolean periodsEnabled = buf.readBoolean();
        LeaderboardPeriod period = buf.readEnum(LeaderboardPeriod.class);
        LeaderboardSort sort = buf.readEnum(LeaderboardSort.class);
        int size = buf.readVarInt();
        if (size < 0 || size > MAX_ROWS) {
            throw new IllegalArgumentException("AlbionMastery: 排行榜包行数非法 " + size);
        }
        List<LeaderboardRow> rows = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            rows.add(LeaderboardRow.read(buf));
        }
        int selfRank = Math.max(0, buf.readVarInt());
        LeaderboardRow selfRow = buf.readBoolean() ? LeaderboardRow.read(buf) : null;
        int total = Math.max(0, buf.readVarInt());
        String query = buf.readUtf(C2SRequestLeaderboardPacket.MAX_QUERY);
        int matched = Math.max(0, buf.readVarInt());
        int[] ranks = null;
        if (buf.readBoolean()) {
            ranks = new int[size];
            for (int i = 0; i < size; i++) {
                ranks[i] = Math.max(1, buf.readVarInt());
            }
        }
        return new S2CLeaderboardPacket(status, periodsEnabled, period, sort, rows, ranks, selfRank, selfRow,
                total, query, matched);
    }

    // 由客户端入口登记，专用服务端上一直是 null
    @FunctionalInterface
    public interface Receiver {
        void accept(Status status, boolean periodsEnabled, LeaderboardPeriod period, LeaderboardSort sort,
                    List<LeaderboardRow> rows, @Nullable int[] ranks, int selfRank,
                    @Nullable LeaderboardRow selfRow, int total, String query, int matched);
    }

    @Nullable
    private static volatile Receiver receiver;

    public static void setReceiver(@Nullable Receiver value) {
        receiver = value;
    }

    public static void handle(S2CLeaderboardPacket packet) {
        Receiver target = receiver;
        if (target != null) {
            target.accept(packet.status, packet.periodsEnabled, packet.period, packet.sort, packet.rows, packet.ranks, packet.selfRank, packet.selfRow, packet.total, packet.query, packet.matched);
        }
    }

    @Override
    public CustomPacketPayload.Type<S2CLeaderboardPacket> type() {
        return TYPE;
    }
}
