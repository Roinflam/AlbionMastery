package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

// 1.20.1 Forge 从 1.9.6 起核过；1.20.1 的 Fabric 版只有到 1.11.1。挂钩只用跨版本稳定的成员，不分档。
public final class PointBlankRules {

    private PointBlankRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.POINT_BLANK, "Point Blank")
                .supports("1.9.6", null)
                .supportsOn("fabric", "1.11.1", null)
                .probe("com.vicmatskiv.pointblank.item.HurtingItem")
                .mixinTargets("com.vicmatskiv.pointblank.");
    }
}
