package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

public final class TinkersRules {

    private TinkersRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.TINKERS, "Tinkers' Construct")
                .format(SourceVersion.Format.STRIP_GAME_PREFIX);
    }
}
