package com.flameforge.albionmastery.client.rank;

import com.flameforge.albionmastery.client.ClientMasteryCache;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.rank.MasteryRank;

import javax.annotation.Nullable;

// 每级段位经验取服务端下发的快照，不读本机配置：看别人罗盘、看排行榜时两边必须按同一个数换算，
// 否则同一个人在不同客户端上段位不一样。
public final class ClientRank {

    private ClientRank() {
    }

    public static int xpPerLevel() {
        return ClientMasteryCache.snapshot().rankXpPerWeaponLevel;
    }

    public static long selfRankXp() {
        return ClientMasteryCache.isSynced() ? rankXpOf(ClientMasteryCache.data()) : 0L;
    }

    public static int selfRank() {
        return MasteryRank.rankFor(selfRankXp());
    }

    public static long rankXpOf(@Nullable MasteryData data) {
        return MasteryRank.rankXpOf(data, xpPerLevel());
    }

    public static long rankXpForLevelSum(long levelSum) {
        return MasteryRank.rankXpForLevelSum(levelSum, xpPerLevel());
    }
}
