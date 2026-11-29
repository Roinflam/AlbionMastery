package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

public final class SimplySwordsRules {

    private SimplySwordsRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.SIMPLY_SWORDS, "Simply Swords")
                .mixinTargets("net.sweenus.simplyswords.");
    }
}
