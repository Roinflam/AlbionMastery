package com.flameforge.albionmastery.api;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.rank.MasteryRank;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;

/**
 * 只在服务端用：段位以服务端的专精数据为准，客户端没有别人的数据。
 * 段位变化经 {@code PlatformEvents} 发出，NeoForge 上是 {@code NeoForge.EVENT_BUS} 上的 {@code MasteryRankChangedEvent}。
 */
public final class MasteryRankApi {

    private MasteryRankApi() {
    }

    /** 玩家当前的段位经验；player 为 null 返回 0。 */
    public static long getRankXp(@Nullable ServerPlayer player) {
        if (player == null) {
            return 0L;
        }
        // 按经验现算等级，不读缓存：别的模组可能在本模组做全量同步之前（登录事件里）就来查
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        return MasteryRank.rankXpOf(MasteryHelper.get(player), snapshot.weaponCurve(),
                snapshot.rankXpPerWeaponLevel);
    }

    /** 玩家当前的段位：0 为无等级，1~30 是启蒙者至崇宗师，31 起是传奇 1、传奇 2……；player 为 null 返回 0。 */
    public static int getRank(@Nullable ServerPlayer player) {
        return MasteryRank.rankFor(getRankXp(player));
    }

    public static long xpForRank(int rank) {
        return MasteryRank.xpForRank(rank);
    }

    public static int rankFor(long rankXp) {
        return MasteryRank.rankFor(rankXp);
    }

    public static Component rankName(int rank) {
        return MasteryRank.name(rank);
    }

    public static int xpPerWeaponLevel() {
        return MasteryConfig.serverSnapshot().rankXpPerWeaponLevel;
    }
}
