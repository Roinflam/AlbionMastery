package com.flameforge.albionmastery.leaderboard;

import java.util.Comparator;

// 全部比完还平手就按名字排，保证同一份数据每次排出来的顺序一样
// 序号进网络包，新的排序方式只能往后加，不能插队
public enum LeaderboardSort {

    MAXED("gui.albionmastery.leaderboard.sort_maxed") {
        @Override
        long primary(LeaderboardRow row) {
            return row.maxed();
        }
    },

    LEVEL_SUM("gui.albionmastery.leaderboard.sort_level_sum") {
        @Override
        long primary(LeaderboardRow row) {
            return row.levelSum();
        }
    },

    UNLOCKED("gui.albionmastery.leaderboard.sort_unlocked") {
        @Override
        long primary(LeaderboardRow row) {
            return row.unlocked();
        }
    },

    // 增量榜只看等级的话，后期玩家刷一整天升不了一级就从日榜上消失了，而新号练两把就升好几级排在他前面
    // 经验是唯一一个「刷了就涨」的维度
    XP("gui.albionmastery.leaderboard.sort_xp") {
        @Override
        long primary(LeaderboardRow row) {
            return row.xpSum();
        }
    },

    // 段位经验 = 等级之和 × 每级段位经验（全服统一的一个数），所以按等级之和排就是按段位经验排，服务端排序不用读配置
    // 只有总榜有：日 / 周 / 月榜的行是增量，换算段位没有意义，见 supports
    RANK("gui.albionmastery.leaderboard.sort_rank") {
        @Override
        long primary(LeaderboardRow row) {
            return row.levelSum();
        }
    };

    private final String nameKey;

    LeaderboardSort(String nameKey) {
        this.nameKey = nameKey;
    }

    public String nameKey() {
        return this.nameKey;
    }

    abstract long primary(LeaderboardRow row);

    public long headline(LeaderboardRow row) {
        return primary(row);
    }

    // 经验排在第一顺位：等级这几项都是台阶，同一级里差着大半级经验的两个人不该看名字定先后
    // 「单件最高」不单独做一种排序：等级上限一到，满级武器的经验也封在同一个数上，全是平手
    public Comparator<LeaderboardRow> comparator() {
        return Comparator.comparingLong(this::primary).reversed()
                .thenComparing(Comparator.comparingLong(LeaderboardRow::xpSum).reversed())
                .thenComparing(Comparator.comparingInt(LeaderboardRow::maxed).reversed())
                .thenComparing(Comparator.comparingInt(LeaderboardRow::levelSum).reversed())
                .thenComparing(Comparator.comparingInt(LeaderboardRow::unlocked).reversed())
                .thenComparing(Comparator.comparingInt(LeaderboardRow::topLevel).reversed())
                .thenComparing(Comparator.comparingLong(LeaderboardRow::topXp).reversed())
                .thenComparing(LeaderboardRow::name, String.CASE_INSENSITIVE_ORDER);
    }

    // 段位按累计值算，日 / 周 / 月榜的行是增量，没有段位可言，所以段位只出现在总榜
    public boolean supports(LeaderboardPeriod period) {
        return this != RANK || !period.isDelta();
    }

    // 序号来自网络包，非法时回落到满级数（任何时间范围下都能用）
    public static LeaderboardSort byOrdinal(int ordinal) {
        LeaderboardSort[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return MAXED;
        }
        return values[ordinal];
    }

    public static LeaderboardSort defaultFor(LeaderboardPeriod period) {
        return period.isDelta() ? XP : RANK;
    }
}
