package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

// 1.21.1 的 NeoForge、Fabric 版从 2.2.0 起核过，1.21 的 1.11.1 没逐个核，不放。挂钩只用跨版本稳定的成员，不分档。
public final class PointBlankRules {

    private PointBlankRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.POINT_BLANK, "Point Blank")
                .supports("2.2.0", null)
                .probe("com.vicmatskiv.pointblank.item.HurtingItem")
                .mixinTargets("com.vicmatskiv.pointblank.");
    }
}
