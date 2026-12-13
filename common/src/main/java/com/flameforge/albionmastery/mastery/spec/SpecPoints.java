package com.flameforge.albionmastery.mastery.spec;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecRules;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.weapon.WeaponKeys;

import java.util.Map;

// 点数不存档，每次按当前等级现算：老存档的等级天然折成点数，服主改配置后点数跟着变；
// 改少了导致花的比有的多时，登录时由 SpecMigration 整份退掉。两端通用，服务端判定升级、客户端界面显示都走这里，数字不会对不上
public final class SpecPoints {

    private SpecPoints() {
    }

    public static int modPointsTotal(MasteryData data, String providerId, MasteryConfig.Snapshot snapshot) {
        SpecRules rules = snapshot.specRules;
        int level = data.getOverallLevel(WeaponKeys.overallKey(providerId));
        return rules.modPointsFromLevel(level, snapshot.maxLevel)
                + rules.modPointsFromRank(SpecializationEffects.rankOf(data, snapshot));
    }

    public static int modPointsSpent(MasteryData data, String providerId, SpecRules rules) {
        int spent = 0;
        for (Specialization spec : Specialization.forSource(providerId)) {
            if (!spec.isStandard()) {
                spent += rules.normalSpent(data.getSpecLevel(spec.key()));
            }
        }
        return spent;
    }

    public static int modPointsAvailable(MasteryData data, String providerId, MasteryConfig.Snapshot snapshot) {
        return modPointsTotal(data, providerId, snapshot) - modPointsSpent(data, providerId, snapshot.specRules);
    }

    public static int breakthroughPointsTotal(MasteryData data, String typeKey, MasteryConfig.Snapshot snapshot) {
        SpecRules rules = snapshot.specRules;
        return rules.breakthroughPointsFromLevel(data.getTypeLevel(typeKey), snapshot.maxLevel)
                + rules.breakthroughPointsFromMaxed(data.getMaxedWeaponCount(typeKey));
    }

    public static int breakthroughPointsSpent(MasteryData data, String typeKey, SpecRules rules) {
        Map<String, Integer> perType = data.getBreakthroughsView().get(typeKey);
        if (perType == null) {
            return 0;
        }
        int spent = 0;
        for (int star : perType.values()) {
            spent += rules.breakthroughSpent(star);
        }
        return spent;
    }

    public static int breakthroughPointsAvailable(MasteryData data, String typeKey,
                                                  MasteryConfig.Snapshot snapshot) {
        return breakthroughPointsTotal(data, typeKey, snapshot)
                - breakthroughPointsSpent(data, typeKey, snapshot.specRules);
    }

    // 冷却按池各记各的，没重置过的池没有冷却
    public static long respecRemainingMillis(MasteryData data, String pool, SpecRules rules, long now) {
        long at = data.getRespecAt(pool);
        if (at <= 0L) {
            return 0L;
        }
        long cooldown = rules.respecCooldownSeconds * 1000L;
        long elapsed = now - at;
        // 系统时间被往回调过时 elapsed 是负数：按冷却已过算，别把玩家永久锁死
        if (elapsed < 0L || elapsed >= cooldown) {
            return 0L;
        }
        return cooldown - elapsed;
    }
}
