package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

// 0.15.x 旧线没有 SpellImpacts，差异太大，不支持。
public final class SpellEngineRules {

    private SpellEngineRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.SPELL_ENGINE, "Spell Engine")
                .supports("1.10", null)
                .probe("net.spell_engine.internals.impact.SpellImpacts")
                .mixinTargets("net.spell_engine.");
    }
}
