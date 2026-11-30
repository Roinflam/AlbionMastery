package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

// 1.21.1 只有 0.4.3 起的版本，第三人称动画集成都在，不分档。
public final class LrTacticalRules {

    private LrTacticalRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.LRTACTICAL, "LR Tactical")
                .supports("0.4.3", null)
                .mixinTargets("me.xjqsh.lrtactical.compat.player_animator.", SourceGateRules.PLAYER_ANIMATOR)
                .mixinTargets("me.xjqsh.lrtactical.");
    }
}
