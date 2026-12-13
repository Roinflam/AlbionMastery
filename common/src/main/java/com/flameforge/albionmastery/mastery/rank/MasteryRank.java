package com.flameforge.albionmastery.mastery.rank;

import com.flameforge.albionmastery.mastery.LevelCurve;
import com.flameforge.albionmastery.mastery.MasteryData;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;

// 段位经验只来自外圈：武器每升一级给固定的段位经验；类型和总体两圈是从武器经验派生的，再算一遍就重复计数。
// 门槛照星际战甲：1~30 段累计 2500 × 段位²（30 段是 2,250,000），之后传奇每段固定再要 147,500；传奇不设上限，MAX_RANK 只防溢出。
// 段位从段位经验现算、不存盘：服主改了等级上限或经验曲线，段位跟着变，不会和武器等级对不上。
public final class MasteryRank {

    public static final int NAMED_RANKS = 30;

    public static final long QUADRATIC_BASE = 2500L;

    public static final long GRAND_MASTER_XP = QUADRATIC_BASE * NAMED_RANKS * NAMED_RANKS;

    public static final long LEGENDARY_STEP = 147_500L;

    public static final int MAX_RANK = NAMED_RANKS + 99_999;

    public static final int TIER_COUNT = 10;

    public enum Metal {
        NONE,
        BRONZE,
        SILVER,
        GOLD
    }

    private MasteryRank() {
    }

    // 武器表里的等级是缓存，调用前要已按当前曲线算过（syncFull、客户端收全量包、看别人罗盘时都会先 recomputeLevels）。
    // 遍历存档里的全部武器，不看本机装没装对应模组，模组被删了练出来的段位经验照样算
    public static long rankXpOf(@Nullable MasteryData data, int xpPerLevel) {
        if (data == null) {
            return 0L;
        }
        long levels = 0L;
        for (MasteryData.WeaponRecord record : data.getWeaponsView().values()) {
            if (record.level > 0) {
                levels += record.level;
            }
        }
        return rankXpForLevelSum(levels, xpPerLevel);
    }

    // 服务端对外接口用这个：刚读档、没做过全量同步的数据里等级缓存全是 0，别的模组在登录事件里先于本模组来查段位会得到 0 段
    public static long rankXpOf(@Nullable MasteryData data, LevelCurve weaponCurve, int xpPerLevel) {
        if (data == null) {
            return 0L;
        }
        long levels = 0L;
        for (MasteryData.WeaponRecord record : data.getWeaponsView().values()) {
            levels += weaponCurve.levelFor(record.xp);
        }
        return rankXpForLevelSum(levels, xpPerLevel);
    }

    public static long rankXpForLevelSum(long levelSum, int xpPerLevel) {
        return Math.max(0L, levelSum) * Math.max(1, xpPerLevel);
    }

    public static long xpForRank(int rank) {
        if (rank <= 0) {
            return 0L;
        }
        int clamped = Math.min(rank, MAX_RANK);
        if (clamped <= NAMED_RANKS) {
            return QUADRATIC_BASE * clamped * clamped;
        }
        return GRAND_MASTER_XP + LEGENDARY_STEP * (clamped - NAMED_RANKS);
    }

    public static int rankFor(long xp) {
        if (xp < QUADRATIC_BASE) {
            return 0;
        }
        if (xp >= GRAND_MASTER_XP) {
            long legendary = (xp - GRAND_MASTER_XP) / LEGENDARY_STEP;
            return (int) Math.min(MAX_RANK, NAMED_RANKS + legendary);
        }
        // 开方有浮点误差，先估再前后各修一步
        int rank = (int) Math.sqrt(xp / (double) QUADRATIC_BASE);
        while (rank < NAMED_RANKS && xpForRank(rank + 1) <= xp) {
            rank++;
        }
        while (rank > 0 && xpForRank(rank) > xp) {
            rank--;
        }
        return rank;
    }

    public static boolean isLegendary(int rank) {
        return rank > NAMED_RANKS;
    }

    public static int legendaryIndex(int rank) {
        return isLegendary(rank) ? rank - NAMED_RANKS : 0;
    }

    public static int tier(int rank) {
        if (rank <= 0) {
            return -1;
        }
        if (isLegendary(rank)) {
            return TIER_COUNT;
        }
        return (rank - 1) / 3;
    }

    // 传奇段位接着循环青铜、白银、黄金，和星际战甲一样只在造型和描边上另做区分
    public static Metal metal(int rank) {
        if (rank <= 0) {
            return Metal.NONE;
        }
        return switch ((rank - 1) % 3) {
            case 0 -> Metal.BRONZE;
            case 1 -> Metal.SILVER;
            default -> Metal.GOLD;
        };
    }

    // 界面上的徽章有自己的渐变配色，这里只要一个能认出金属的主色
    public static int chatColor(int rank) {
        return switch (metal(rank)) {
            case BRONZE -> 0xD9935A;
            case SILVER -> 0xD5DCE6;
            case GOLD -> 0xF5CD55;
            default -> 0x9C8E70;
        };
    }

    public static Component name(int rank) {
        if (isLegendary(rank)) {
            return Component.translatable("rank.albionmastery.legendary", legendaryIndex(rank));
        }
        return Component.translatable("rank.albionmastery.name." + Math.max(0, rank));
    }

    public static long xpIntoRank(long xp) {
        return Math.max(0L, xp - xpForRank(rankFor(xp)));
    }

    public static long rankSpan(long xp) {
        int rank = rankFor(xp);
        if (rank >= MAX_RANK) {
            return 0L;
        }
        return xpForRank(rank + 1) - xpForRank(rank);
    }

    public static float progress(long xp) {
        long span = rankSpan(xp);
        if (span <= 0L) {
            return 1.0F;
        }
        return Math.min(1.0F, xpIntoRank(xp) / (float) span);
    }
}
