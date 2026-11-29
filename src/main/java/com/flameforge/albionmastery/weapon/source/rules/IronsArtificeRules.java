package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

// 下限照原先依赖声明里的 [1.20.1-1.1.1,)。
public final class IronsArtificeRules {

    private IronsArtificeRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.IRONS_ARTIFICE, "Iron's Arms 'n Artifice")
                .format(SourceVersion.Format.STRIP_GAME_PREFIX)
                .supports("1.1.1", null);
    }
}
