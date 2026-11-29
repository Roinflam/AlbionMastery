package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.event.SweetMagicCombatHandler;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.minecraftforge.common.MinecraftForge;

public final class SweetMagicRegistration {

    private SweetMagicRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.SWEETMAGIC)) {
            MinecraftForge.EVENT_BUS.register(SweetMagicCombatHandler.class);
        }
    }
}
