package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

// 原版 SlashBlade 和 Resharped 同 modid，只有 Resharped 带定义表这个类。
// 1.21.1 的 2.0.2 起拔刀技、刀魂两个事件都在，不分档。
public final class SlashBladeRules {

    private SlashBladeRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.SLASHBLADE, "SlashBlade: Resharped")
                .supports("2.0.2", null)
                .probe("mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition")
                .mixinTargets("mods.flammpfeil.slashblade.");
    }
}
