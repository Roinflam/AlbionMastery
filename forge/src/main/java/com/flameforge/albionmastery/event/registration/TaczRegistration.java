package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.event.GunCombatHandler;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.minecraftforge.common.MinecraftForge;

public final class TaczRegistration {

    private TaczRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.TACZ)) {
            MinecraftForge.EVENT_BUS.register(GunCombatHandler.class);
        }
    }
}
