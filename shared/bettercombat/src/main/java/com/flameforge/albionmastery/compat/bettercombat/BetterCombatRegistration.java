package com.flameforge.albionmastery.compat.bettercombat;

import com.flameforge.albionmastery.weapon.source.MeleeAttackStack;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;

// 不是来源：不登记适配器，原版近战的类型键也不按它的武器分类细分，装卸它不会让记录换类型
public final class BetterCombatRegistration {

    private BetterCombatRegistration() {
    }

    public static void register() {
        if (!SourceGate.isEnabled(SourceGateRules.BETTER_COMBAT)) {
            return;
        }
        // 2.1.0 起它的攻击距离直接读交互距离属性，距离特化挂在那个属性上就够了，不另接距离扩展，否则乘两次
        MeleeAttackStack.setOverride(BetterCombatSupport::offHandAttackStack);
    }
}
