package com.flameforge.albionmastery.fabric.compat;

import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;

/** 闸门判拔刀剑启用才去碰 {@link SlashBladeFabricEvents}，没装拔刀剑时不加载它的事件类。 */
public final class SlashBladeFabricRegistration {

    private SlashBladeFabricRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.SLASHBLADE)) {
            SlashBladeFabricEvents.register();
        }
    }
}
