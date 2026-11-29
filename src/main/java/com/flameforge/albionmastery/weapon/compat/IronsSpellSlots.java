package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.rules.IronsRules;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.api.spells.SpellSlot;

import javax.annotation.Nullable;

/**
 * {@code ISpellContainer.getActiveSpells()} 的元素：3.15 起是 {@code SpellSlot}，之前是 {@code SpellData}。
 * 擦除后返回值都是 {@code List}，强转放在各自的内部类里，旧版不会去解析 {@code SpellSlot}。
 */
final class IronsSpellSlots {

    private static final boolean LEGACY = IronsRules.TIER_LEGACY.equals(SourceGate.tier(SourceGateRules.IRONS));

    private IronsSpellSlots() {
    }

    @Nullable
    static AbstractSpell spellOf(Object element) {
        return LEGACY ? Legacy.spellOf(element) : Current.spellOf(element);
    }

    private static final class Current {
        static AbstractSpell spellOf(Object element) {
            return ((SpellSlot) element).getSpell();
        }
    }

    private static final class Legacy {
        static AbstractSpell spellOf(Object element) {
            return ((SpellData) element).getSpell();
        }
    }
}
