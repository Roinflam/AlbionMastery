package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

// 版本串带游戏版本前缀（1.21-3.8.10、1.21.1-3.16.3）。1.21.1 从 3.8.0 起支持。
// SpellCooldownAddedEvent 3.14.0 还没有、3.14.2 有（3.14.1 没拿到包，按 3.14.2 分档），之前的冷却走 LegacySpellCooldownMixin。
// 注册冷却监听时另查事件类文件，档界偏了也不会两条路同时开。
// Geomancy Plus 的法术范围 Mixin 也归这里：它们调的是本模组对铁魔法的范围保护。
public final class IronsRules {

    public static final String TIER_LEGACY = "legacy";
    public static final String TIER_CURRENT = "current";

    private IronsRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.IRONS, "Iron's Spells 'n Spellbooks")
                .format(SourceVersion.Format.STRIP_GAME_PREFIX)
                .supports("3.8.0", null)
                .tier(TIER_LEGACY, "3.8.0", "3.14.2")
                .tier(TIER_CURRENT, "3.14.2", null)
                .mixinOnlyIn("LegacySpellCooldownMixin", TIER_LEGACY)
                .mixinTargets("io.redspace.ironsspellbooks.")
                .mixinTargets("com.gametechbc.gtbcs_geomancy_plus.", "gtbcs_geomancy_plus");
    }
}
