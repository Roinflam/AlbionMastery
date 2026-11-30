package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

public final class SweetMagicRules {

    private SweetMagicRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.SWEETMAGIC, "Sweet Magic")
                .format(SourceVersion.Format.STRIP_GAME_PREFIX)
                .mixinTargets("sweetmagic.");
    }
}
