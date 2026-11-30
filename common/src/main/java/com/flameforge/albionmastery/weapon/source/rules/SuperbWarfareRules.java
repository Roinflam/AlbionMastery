package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

// ShootEvent 从 0.8.9 才有。手感类 Mixin 只放行 0.8.9.2 档：handleGunShoot、tryStartReload 的签名在两档之间变了。
public final class SuperbWarfareRules {

    public static final String TIER_0889 = "t0889";
    public static final String TIER_08892 = "t08892";

    private SuperbWarfareRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.SUPERB_WARFARE, "Superb Warfare")
                .supports("0.8.9", null)
                .tier(TIER_0889, "0.8.9", "0.8.9.2")
                .tier(TIER_08892, "0.8.9.2", null)
                .probe("com.atsuishio.superbwarfare.api.event.ShootEvent")
                .mixinTargets("com.atsuishio.superbwarfare.");
    }
}
