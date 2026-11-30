package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

// ShootEvent 从 0.8.9 才有。手感类 Mixin 只放行 0.8.9.2 档：handleGunShoot、tryStartReload 的签名在两档之间变了。
// 0.8.9.2 档封顶：它的内部方法每个小版本都在改，没核过的新版本只开事件那一侧（加伤、经验、补弹），手感类不应用
public final class SuperbWarfareRules {

    public static final String TIER_0889 = "t0889";
    public static final String TIER_08892 = "t08892";

    private SuperbWarfareRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.SUPERB_WARFARE, "Superb Warfare")
                // ReFabricated 的版本串是 1.20.1-0.8.9.2-08a12e7fa2，Forge 版是 0.8.9.2
                .format(SourceVersion.Format.STRIP_GAME_PREFIX)
                .supports("0.8.9", null)
                .tier(TIER_0889, "0.8.9", "0.8.9.2")
                .tier(TIER_08892, "0.8.9.2", "0.8.9.3")
                .probe("com.atsuishio.superbwarfare.api.event.ShootEvent")
                .mixinTargets("com.atsuishio.superbwarfare.")
                .mixinOnlyIn("superbwarfare.SwClientGunMixin", TIER_08892)
                .mixinOnlyIn("superbwarfare.SwReloadMixin", TIER_08892)
                .mixinOnlyIn("superbwarfare.SwGunDataMixin", TIER_08892)
                .mixinOnlyIn("superbwarfare.SwBoltMixin", TIER_08892)
                .mixinOnlyIn("superbwarfare.SwGunItemMixin", TIER_08892)
                .mixinOnlyIn("superbwarfare.SwRespawnReloadMixin", TIER_08892);
    }
}
