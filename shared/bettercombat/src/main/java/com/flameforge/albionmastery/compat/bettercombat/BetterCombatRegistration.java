package com.flameforge.albionmastery.compat.bettercombat;

import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.source.MeleeAttackStack;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.bettercombat.api.client.AttackRangeExtensions;

// 不是来源：不登记适配器，原版近战的类型键也不按它的武器分类细分，装卸它不会让记录换类型
public final class BetterCombatRegistration {

    private BetterCombatRegistration() {
    }

    public static void register() {
        if (!SourceGate.isEnabled(SourceGateRules.BETTER_COMBAT)) {
            return;
        }
        MeleeAttackStack.setOverride(BetterCombatSupport::offHandAttackStack);
        if (Platform.get().isClient()) {
            AttackRangeExtensions.register(BetterCombatSupport::attackRange);
        }
    }
}
