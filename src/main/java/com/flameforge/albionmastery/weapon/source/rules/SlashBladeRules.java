package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

// 原版 SlashBlade 和 Resharped 同 modid，只有 Resharped 带定义表这个类。
// 1.4.44 起才有刀魂事件；1.9.63 起拔刀技改发 PerformSlashArtEvent，之前同一处发的是 ChargeActionEvent。
public final class SlashBladeRules {

    public static final String TIER_CHARGE_ACTION = "charge_action";
    public static final String TIER_PERFORM_SLASH_ART = "perform_slash_art";

    private SlashBladeRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.SLASHBLADE, "SlashBlade: Resharped")
                .supports("1.4.44", null)
                .tier(TIER_CHARGE_ACTION, "1.4.44", "1.9")
                .tier(TIER_PERFORM_SLASH_ART, "1.9", null)
                .probe("mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition")
                .mixinTargets("mods.flammpfeil.slashblade.");
    }
}
