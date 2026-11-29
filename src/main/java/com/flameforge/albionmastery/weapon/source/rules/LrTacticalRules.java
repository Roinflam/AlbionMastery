package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

// 下限照原先依赖声明里的 [0.4,)。
public final class LrTacticalRules {

    private LrTacticalRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.LRTACTICAL, "LR Tactical")
                .supports("0.4", null)
                .mixinTargets("me.xjqsh.lrtactical.compat.player_animator.", SourceGateRules.PLAYER_ANIMATOR)
                .mixinTargets("me.xjqsh.lrtactical.");
    }
}
