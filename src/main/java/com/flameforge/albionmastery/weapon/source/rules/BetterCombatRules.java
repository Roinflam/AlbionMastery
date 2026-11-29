package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

public final class BetterCombatRules {

    private BetterCombatRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.BETTER_COMBAT, "Better Combat")
                .mixinTargets("net.bettercombat.");
    }
}
