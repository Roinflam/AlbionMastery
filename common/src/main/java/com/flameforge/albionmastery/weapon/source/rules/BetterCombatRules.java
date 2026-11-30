package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

// 2.1.0 起攻击距离读交互距离属性，距离特化不用另接；2.0.x 只看武器文件里的距离，不接。
// 用到的几个类成员 2.0.0、2.4.0 里都在。版本串是 2.4.0+1.21.1 这种，取前面的数字段
public final class BetterCombatRules {

    private BetterCombatRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.BETTER_COMBAT, "Better Combat")
                .supports("2.1.0", null)
                .probe("net.bettercombat.api.EntityPlayer_BetterCombat")
                .mixinTargets("net.bettercombat.");
    }
}
