package com.flameforge.albionmastery.mastery;

// 构造时一次性算好累计经验表，之后换算都是查表 + 二分，不在伤害事件这种热路径里做 Math.pow
// 服务端由配置构造，客户端由服务端下发的配置快照构造，保证两端显示的等级一致
public final class LevelCurve {

    private final int maxLevel;

    private final long[] cumulative;

    public LevelCurve(int maxLevel, double base, double exponent) {
        this.maxLevel = Math.max(1, maxLevel);
        this.cumulative = new long[this.maxLevel + 1];
        double safeBase = Math.max(0.01D, base);
        double safeExponent = Math.max(0.0D, exponent);
        long acc = 0L;
        for (int level = 1; level <= this.maxLevel; level++) {
            long need = Math.max(1L, Math.round(safeBase * Math.pow(level, safeExponent)));
            // 防溢出：单个玩家单件武器的总经验不可能接近 Long.MAX_VALUE，这里只做兜底
            acc = acc > Long.MAX_VALUE - need ? Long.MAX_VALUE : acc + need;
            this.cumulative[level] = acc;
        }
    }

    public int getMaxLevel() {
        return this.maxLevel;
    }

    public int levelFor(long totalXp) {
        if (totalXp <= 0L) {
            return 0;
        }
        if (totalXp >= this.cumulative[this.maxLevel]) {
            return this.maxLevel;
        }
        int low = 0;
        int high = this.maxLevel;
        while (low < high) {
            int mid = (low + high + 1) >>> 1;
            if (this.cumulative[mid] <= totalXp) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        return low;
    }

    public long totalXpToReach(int level) {
        int clamped = Math.max(0, Math.min(this.maxLevel, level));
        return this.cumulative[clamped];
    }

    public long xpInCurrentLevel(long totalXp) {
        int level = levelFor(totalXp);
        if (level >= this.maxLevel) {
            return 0L;
        }
        return Math.max(0L, totalXp - this.cumulative[level]);
    }

    public long xpForCurrentLevelSpan(long totalXp) {
        int level = levelFor(totalXp);
        if (level >= this.maxLevel) {
            return 0L;
        }
        return this.cumulative[level + 1] - this.cumulative[level];
    }

    public long xpRemainingToNextLevel(long totalXp) {
        int level = levelFor(totalXp);
        if (level >= this.maxLevel) {
            return 0L;
        }
        return Math.max(0L, this.cumulative[level + 1] - totalXp);
    }
}
