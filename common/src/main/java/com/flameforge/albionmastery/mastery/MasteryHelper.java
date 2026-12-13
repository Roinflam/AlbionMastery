package com.flameforge.albionmastery.mastery;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.platform.PlatformData;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

// 显式接收 MasteryData 和 MasteryConfig.Snapshot，不在内部取「当前端」的数据，两端算出来的结果才必然一致
public final class MasteryHelper {

    private MasteryHelper() {
    }

    @Nullable
    public static MasteryData get(@Nullable Player player) {
        if (player == null) {
            return null;
        }
        return PlatformData.get().mastery(player);
    }

    public static Bonus computeBonus(@Nullable MasteryData data, ResolvedWeapon weapon,
                                     MasteryConfig.Snapshot snapshot) {
        if (data == null) {
            return new Bonus(0, 0, 0, 0, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, false);
        }

        int overallLevel = data.getOverallLevel(weapon.overallKey());
        int typeLevel = data.getTypeLevel(weapon.typeKey());
        int weaponLevel = data.getWeaponLevel(weapon.weaponKey());
        // 含本武器自己：自己练出来的等级也算进联动
        int typeLevelSum = data.getTypeLevelSum(weapon.typeKey());

        // 不同武器体系的基础强度跨度很大，同一套专精百分比会让原版没感觉、模组武器失控：
        // 先按来源取倍率再作用到三层和同类型联动，不碰特化；单件武器另有 weaponDamageMultipliers，和来源倍率叠乘
        double sourceMultiplier = snapshot.masteryDamageMultiplier(weapon.providerId())
                * snapshot.weaponDamageMultiplier(weapon.weaponKey());
        double fromOverall = overallLevel * snapshot.overallDamagePerLevel * sourceMultiplier;
        double fromType = typeLevel * snapshot.typeDamagePerLevel * sourceMultiplier;
        double fromSelf = weaponLevel * snapshot.weaponDamagePerLevel * sourceMultiplier;
        double fromOthers = typeLevelSum * snapshot.weaponCrossDamagePerLevel * sourceMultiplier;
        double raw = fromOverall + fromType + fromSelf + fromOthers;

        boolean capped = raw > snapshot.maxTotalDamageBonus;
        double total = capped ? snapshot.maxTotalDamageBonus : raw;

        return new Bonus(overallLevel, typeLevel, weaponLevel, typeLevelSum,
                fromOverall, fromType, fromSelf, fromOthers, total, capped);
    }

    // 三层拿到的经验数量相同，难度差异全在各自的等级曲线里，「类型是 3 倍肝度」才是个确定的数；
    // 按比例少发经验的话，用的武器越多类型反而升得越快。
    // 只应在服务端调用。
    public static boolean awardXp(MasteryData data, ResolvedWeapon weapon, long amount,
                                  MasteryConfig.Snapshot snapshot) {
        return awardXp(data, weapon, amount, snapshot, true);
    }

    // 打怪、命中这类玩出来的经验乘学习点；管理员用指令给的不乘，指令里写多少就该进多少
    public static boolean awardXp(MasteryData data, ResolvedWeapon weapon, long amount,
                                  MasteryConfig.Snapshot snapshot, boolean applyStudy) {
        return awardXp(data, weapon, amount, snapshot, applyStudy, null);
    }

    // 一次击杀要发给好几件武器时（法术的几个符文、主副手）传同一张表：
    // 武器各记各的，类型和总体同一个键只记第一次，总体经验不会因为手里武器多就翻倍
    public static boolean awardXp(MasteryData data, ResolvedWeapon weapon, long amount,
                                  MasteryConfig.Snapshot snapshot, boolean applyStudy,
                                  @Nullable java.util.Set<String> credited) {
        if (amount <= 0L) {
            return false;
        }
        if (applyStudy) {
            // 特化的经验倍率和管理员设的学习倍率是两回事，分别乘：前者是玩家自己选的，后者是管理员给的
            double specGain = SpecializationEffects.forData(data, weapon, snapshot).xpGain();
            if (specGain != 1.0D) {
                amount = Math.max(1L, roundRandomly(amount * specGain));
            }
            // 单件武器的经验倍率（weaponXpMultipliers）：太好刷 / 太难刷时由服主调；
            // 武器、类型、来源三层拿到的是同一个数，所以一起涨
            double weaponGain = snapshot.weaponXpMultiplier(weapon.weaponKey());
            if (weaponGain != 1.0D) {
                if (weaponGain <= 0.0D) {
                    return false;
                }
                amount = Math.max(1L, roundRandomly(amount * weaponGain));
            }
            double multiplier = data.getStudyMultiplier();
            if (multiplier != 1.0D) {
                // 保底 1：倍率 0.5 时不该让每次击杀都变成 0 经验
                amount = Math.max(1L, roundRandomly(amount * multiplier));
            }
            // 倍率被设成 0 的玩家就是不涨经验，这是管理员的本意，直接返回
            if (multiplier <= 0.0D) {
                return false;
            }
        }
        int cap = snapshot.levelCap(data.getCapStage());
        boolean levelUp = data.addWeaponXp(weapon.weaponKey(), weapon.typeKey(), amount,
                snapshot.weaponCurve(), cap);
        if (levelUp && applyStudy) {
            // 只有「玩」出来的升级才算：段位因此晋升时要通告全服，管理员直接给的不算
            data.markGameplayWeaponLevelUp();
        }
        if (credited == null || credited.add("t" + weapon.typeKey())) {
            levelUp |= data.addTypeXp(weapon.typeKey(), amount, snapshot.typeCurve(), cap);
        }
        if (credited == null || credited.add("o" + weapon.overallKey())) {
            levelUp |= data.addOverallXp(weapon.overallKey(), amount, snapshot.overallCurve(), cap);
        }
        return levelUp;
    }

    // 向下取整的话，一次只给 1 点经验的击杀乘 1.2 永远还是 1，经验加成的特化等于没用
    private static long roundRandomly(double value) {
        long whole = (long) Math.floor(value);
        return java.util.concurrent.ThreadLocalRandom.current().nextDouble() < value - whole ? whole + 1L : whole;
    }

    // from* 和 total 都是加成比例，0.35 即 +35%，最终伤害倍率是 1 + total
    public record Bonus(int overallLevel,
                        int typeLevel,
                        int weaponLevel,
                        int typeLevelSum,
                        double fromOverall,
                        double fromType,
                        double fromSelf,
                        double fromOthers,
                        double total,
                        boolean capped) {

        public double multiplier() {
            return 1.0D + this.total;
        }
    }
}


