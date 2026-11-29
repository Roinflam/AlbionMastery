package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.event.ArsCombatHandler;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.minecraftforge.common.MinecraftForge;

public final class ArsNouveauRegistration {

    private ArsNouveauRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.ARS_NOUVEAU)) {
            MinecraftForge.EVENT_BUS.register(ArsCombatHandler.class);
        }
    }
}
