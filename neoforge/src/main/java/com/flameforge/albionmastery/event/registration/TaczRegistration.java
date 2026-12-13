package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.event.GunCombatHandler;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.neoforged.neoforge.common.NeoForge;

public final class TaczRegistration {

    private TaczRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.TACZ)) {
            NeoForge.EVENT_BUS.register(GunCombatHandler.class);
        }
    }
}
