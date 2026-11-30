package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

// 1.21.1 上有官方 1.2 起的版本，另有沿用 1.20.1 旧代码的非官方移植（1.1.6-hotfix-r5、1.1.8-hotfix-r7，modid 和包名同官方）。
// 移植版的开火脚本、音效、动画和 1.20.1 同号版本一样：1.1.6 按各 Modifier 的 ID 取属性，1.1.8 起按 GunProperties 取；
// 两个移植版的开枪音效都还是 ResourceLocation 版 playClientSound，1.2 起才改用 SoundData、动画改走 elapsedSinceLastUpdate。
public final class TaczRules {

    public static final String TIER_115 = "t115";
    public static final String TIER_118 = "t118";
    public static final String TIER_120 = "t120";

    private TaczRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.TACZ, "TACZ")
                .format(SourceVersion.Format.EMBEDDED_UPSTREAM_OR_LEADING)
                .supports("1.1.6", null)
                // Fabric 上是 TaCZ: Refabricated，版本串里嵌着上游版本；shared/tacz 只对着 1.2 写，跟 1.1.x 的移植线不接
                .supportsOn("fabric", "1.2", null)
                .tier(TIER_115, "1.1.6", "1.1.8")
                .tier(TIER_118, "1.1.8", "1.2")
                .tier(TIER_120, "1.2", null)
                .mixinTargets("com.tacz.guns.compat.playeranimator.", SourceGateRules.PLAYER_ANIMATOR)
                .mixinTargets("com.tacz.guns.")
                // 移植版的变体在 neoforge 模块，与版本无关的和 1.2 档的在 shared/tacz（Mixin 名带 tacz. 前缀）
                .mixinOnlyIn("GunShootMixin115", TIER_115)
                .mixinOnlyIn("LocalBurstRateMixin115", TIER_115)
                .mixinOnlyIn("GunHudAmmoMixinPort", TIER_115, TIER_118)
                .mixinOnlyIn("ObjectAnimationRunnerMixinPort", TIER_115, TIER_118)
                .mixinOnlyIn("GunSoundMixinPort", TIER_115, TIER_118)
                .mixinOnlyIn("tacz.GunSpreadMixin", TIER_118, TIER_120)
                .mixinOnlyIn("tacz.GunBulletSpeedMixin", TIER_118, TIER_120)
                .mixinOnlyIn("tacz.GunSoundMixin120", TIER_120)
                .mixinOnlyIn("tacz.GunSoundDataMixin", TIER_120);
    }
}
