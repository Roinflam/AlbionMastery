package com.flameforge.albionmastery.fabric.compat;

import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;

/** 闸门判 TACZ 启用才去碰 {@link TaczFabricEvents}，没装 TACZ 时不加载它的事件类。 */
public final class TaczFabricRegistration {

    private TaczFabricRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.TACZ)) {
            TaczFabricEvents.register();
        }
    }
}
