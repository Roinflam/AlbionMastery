package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

// 版本串带游戏版本前缀（1.20.1-3.16.2）。1.20.1 上 3.4.0.11 之后直接是 3.15.0，中间没有版本。
// 3.4.0 及更早的血步、霜步、传送调的是 getSpellPower，施法事件也不全，不支持。
// 3.15.0 起才有 SpellCooldownAddedEvent 和 SpellSlot，之前的冷却走 LegacySpellCooldownMixin。
// Geomancy Plus 的法术范围 Mixin 也归这里：它们调的是本模组对铁魔法的范围保护。
public final class IronsRules {

    public static final String TIER_LEGACY = "legacy";
    public static final String TIER_CURRENT = "current";

    private IronsRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.IRONS, "Iron's Spells 'n Spellbooks")
                .format(SourceVersion.Format.STRIP_GAME_PREFIX)
                .supports("3.4.0.1", null)
                .tier(TIER_LEGACY, "3.4.0.1", "3.15")
                .tier(TIER_CURRENT, "3.15", null)
                .mixinOnlyIn("LegacySpellCooldownMixin", TIER_LEGACY)
                .mixinTargets("io.redspace.ironsspellbooks.")
                .mixinTargets("com.gametechbc.gtbcs_geomancy_plus.", "gtbcs_geomancy_plus");
    }
}
