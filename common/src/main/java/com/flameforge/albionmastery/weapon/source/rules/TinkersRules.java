package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

// Fabric 上是 Hephaestus（同 modid 同包），只核过它的 3.6.4
public final class TinkersRules {

    private TinkersRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.TINKERS, "Tinkers' Construct")
                .format(SourceVersion.Format.STRIP_GAME_PREFIX)
                .supportsOn("fabric", "3.6.4", null);
    }
}
