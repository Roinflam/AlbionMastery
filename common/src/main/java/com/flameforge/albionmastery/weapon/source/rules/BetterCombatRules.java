package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

// 攻击距离扩展 AttackRangeExtensions 从 1.7.3 起才有；1.7.3 和 1.9.0 两个平台的 jar 里用到的几个类成员一致。
// 版本串是 1.9.0+1.20.1 这种，取前面的数字段
public final class BetterCombatRules {

    private BetterCombatRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.BETTER_COMBAT, "Better Combat")
                .supports("1.7.3", null)
                .probe("net.bettercombat.api.EntityPlayer_BetterCombat")
                .probe("net.bettercombat.api.client.AttackRangeExtensions")
                .mixinTargets("net.bettercombat.");
    }
}
