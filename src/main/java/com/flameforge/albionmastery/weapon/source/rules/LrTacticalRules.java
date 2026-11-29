package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

// 0.2.4 起本模组用到的接口都在。第三人称动画集成（compat.player_animator 下两个类）0.4 才有，
// 那两个 Mixin 只在 0.4 档放行，0.2.4 / 0.3.0 上挥砍动画不跟攻速。
public final class LrTacticalRules {

    public static final String TIER_02 = "l02";
    public static final String TIER_04 = "l04";

    private LrTacticalRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.LRTACTICAL, "LR Tactical")
                .supports("0.2.4", null)
                .tier(TIER_02, "0.2.4", "0.4")
                .tier(TIER_04, "0.4", null)
                .mixinTargets("me.xjqsh.lrtactical.compat.player_animator.", SourceGateRules.PLAYER_ANIMATOR)
                .mixinTargets("me.xjqsh.lrtactical.")
                .mixinOnlyIn("LrTacticalIdleAnimationMixin", TIER_04)
                .mixinOnlyIn("MeleeThirdPersonAnimMixin", TIER_04);
    }
}
