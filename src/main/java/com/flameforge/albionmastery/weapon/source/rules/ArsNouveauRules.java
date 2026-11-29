package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

// 下限照原先依赖声明里的 [4.12,)。
public final class ArsNouveauRules {

    private ArsNouveauRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.ARS_NOUVEAU, "Ars Nouveau")
                .format(SourceVersion.Format.STRIP_GAME_PREFIX)
                .supports("4.12", null)
                .mixinTargets("com.hollingsworth.arsnouveau.");
    }
}
