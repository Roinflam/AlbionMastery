package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

// 下限照原先依赖声明里的 [1.1,)。
public final class TaczRules {

    private TaczRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.TACZ, "TACZ")
                .format(SourceVersion.Format.EMBEDDED_UPSTREAM_OR_LEADING)
                .supports("1.1", null)
                .mixinTargets("com.tacz.guns.compat.playeranimator.", SourceGateRules.PLAYER_ANIMATOR)
                .mixinTargets("com.tacz.guns.");
    }
}
