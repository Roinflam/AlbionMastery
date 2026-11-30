package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// 原版 SlashBlade 和 Resharped 同 modid，只有 Resharped 带定义表这个类。
// 1.21.1 的 2.0.2 起拔刀技、刀魂两个事件都在，不分档。
public final class SlashBladeRules {

    // SlashBlade: Refabricated 的版本是 1.21.1-1.5.1-Resharped-2.0.5，判版本看后面嵌着的上游版本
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
                .supports("2.0.2", null)
                // Fabric 上是 Refabricated，只对着跟上游 2.0.5 的 1.5.x 核过；1.4.x 跟的是 1.20.1 的 1.9.65，刀状态的取法不同
                .supportsOn("fabric", "2.0.5", null)
                .probe("mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition")
                .mixinTargets("mods.flammpfeil.slashblade.");
    }
}
