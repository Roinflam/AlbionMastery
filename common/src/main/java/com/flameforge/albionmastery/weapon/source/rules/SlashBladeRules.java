package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// 原版 SlashBlade 和 Resharped 同 modid，只有 Resharped 带定义表这个类。
// 1.4.44 起才有刀魂事件；1.9.63 起拔刀技改发 PerformSlashArtEvent，之前同一处发的是 ChargeActionEvent。
public final class SlashBladeRules {

    public static final String TIER_CHARGE_ACTION = "charge_action";
    public static final String TIER_PERFORM_SLASH_ART = "perform_slash_art";

    // SlashBlade: Refabricated 的版本是 1.20.1-1.4.0-Resharped-1.9.65，判档看后面嵌着的上游版本
    private static final Pattern EMBEDDED_RESHARPED = Pattern.compile("(?i)resharped-(\\d+(?:\\.\\d+)*)");

    private static final SourceVersion.Format FORMAT = raw -> {
        Matcher matcher = EMBEDDED_RESHARPED.matcher(raw);
        return matcher.find() ? SourceVersion.of(matcher.group(1)) : SourceVersion.Format.LEADING_NUMBERS.extract(raw);
    };

    private SlashBladeRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.SLASHBLADE, "SlashBlade: Resharped")
                .format(FORMAT)
                .supports("1.4.44", null)
                // Fabric 上是 Refabricated，只对着跟上游 1.9.65 的 1.4.0 核过；更早的跟 1.8.61，事件和 Forge 旧版档对不上
                .supportsOn("fabric", "1.9.65", null)
                .tier(TIER_CHARGE_ACTION, "1.4.44", "1.9")
                .tier(TIER_PERFORM_SLASH_ART, "1.9", null)
                .probe("mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition")
                .mixinTargets("mods.flammpfeil.slashblade.");
    }
}
