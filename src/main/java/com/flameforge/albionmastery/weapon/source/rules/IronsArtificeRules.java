package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

// 1.1.0 是 1.20.1 上第一个版本，用到的类和方法从 1.1.0 到 1.2.0 签名都没变。
public final class IronsArtificeRules {

    private IronsArtificeRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.IRONS_ARTIFICE, "Iron's Arms 'n Artifice")
                .format(SourceVersion.Format.STRIP_GAME_PREFIX)
                .supports("1.1.0", null);
    }
}
