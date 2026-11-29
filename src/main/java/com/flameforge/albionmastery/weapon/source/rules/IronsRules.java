package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

// 版本串带游戏版本前缀（1.20.1-3.16.2）。下限照原先依赖声明里的 [1.20.1-3.16,)。
// Geomancy Plus 的法术范围 Mixin 也归这里：它们调的是本模组对铁魔法的范围保护。
public final class IronsRules {

    private IronsRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.IRONS, "Iron's Spells 'n Spellbooks")
                .format(SourceVersion.Format.STRIP_GAME_PREFIX)
                .supports("3.16", null)
                .mixinTargets("io.redspace.ironsspellbooks.")
                .mixinTargets("com.gametechbc.gtbcs_geomancy_plus.", "gtbcs_geomancy_plus");
    }
}
