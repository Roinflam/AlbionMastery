package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

// 1.0.x 少的东西太多（1.0.3 以前连开火脚本类都没有），从 1.1.4 起支持。
// 档按开火脚本里取属性的写法和音效接口分：1.1.4 按字符串键取、没有背包直读；1.1.5～1.1.6 按各 Modifier 的 ID 取；
// 1.1.7 起按 GunProperties 取；1.1.8 开枪音效改走 9 参 playClientSound；1.2 起音效改用 SoundData、动画改走 elapsedSinceLastUpdate。
public final class TaczRules {

    public static final String TIER_114 = "t114";
    public static final String TIER_115 = "t115";
    public static final String TIER_117 = "t117";
    public static final String TIER_118 = "t118";
    public static final String TIER_120 = "t120";

    private TaczRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.TACZ, "TACZ")
                .format(SourceVersion.Format.EMBEDDED_UPSTREAM_OR_LEADING)
                .supports("1.1.4", null)
                // Fabric 上是 TaCZ: Refabricated，版本串里嵌着上游版本；shared/tacz 只对着 1.2 写，更早的移植线不接
                .supportsOn("fabric", "1.2", null)
                .tier(TIER_114, "1.1.4", "1.1.5")
                .tier(TIER_115, "1.1.5", "1.1.7")
                .tier(TIER_117, "1.1.7", "1.1.8")
                .tier(TIER_118, "1.1.8", "1.2")
                .tier(TIER_120, "1.2", null)
                .mixinTargets("com.tacz.guns.compat.playeranimator.", SourceGateRules.PLAYER_ANIMATOR)
                .mixinTargets("com.tacz.guns.")
                // 1.1.x 的变体在 forge 模块，与版本无关的和 1.2 档的在 shared/tacz（Mixin 名带 tacz. 前缀）
                .mixinOnlyIn("GunShootMixin114", TIER_114)
                .mixinOnlyIn("GunShootMixin115", TIER_115)
                .mixinOnlyIn("GunFireRateMixin114", TIER_114)
                .mixinOnlyIn("GunHudAmmoMixin115", TIER_115, TIER_117, TIER_118)
                .mixinOnlyIn("LocalBurstRateMixin114", TIER_114, TIER_115, TIER_117)
                .mixinOnlyIn("ObjectAnimationRunnerMixin11x", TIER_114, TIER_115, TIER_117, TIER_118)
                .mixinOnlyIn("GunSoundMixin", TIER_114, TIER_115, TIER_117, TIER_118)
                .mixinOnlyIn("tacz.GunSpreadMixin", TIER_117, TIER_118, TIER_120)
                .mixinOnlyIn("tacz.GunBulletSpeedMixin", TIER_117, TIER_118, TIER_120)
                .mixinOnlyIn("tacz.GunSoundMixin120", TIER_120)
                .mixinOnlyIn("tacz.GunSoundDataMixin", TIER_120);
    }
}
