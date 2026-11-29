package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

// 原版 SlashBlade 和 Resharped 同 modid、版本号重叠，只有 Resharped 带定义表这个类。
// 下限照原先依赖声明里的 [1.9,)。
public final class SlashBladeRules {

    private SlashBladeRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.SLASHBLADE, "SlashBlade: Resharped")
                .supports("1.9", null)
                .probe("mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition")
                .mixinTargets("mods.flammpfeil.slashblade.");
    }
}
