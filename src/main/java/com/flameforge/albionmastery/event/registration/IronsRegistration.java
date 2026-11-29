package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.event.SpellCombatHandler;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.minecraftforge.common.MinecraftForge;

public final class IronsRegistration {

    private IronsRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.IRONS)) {
            MinecraftForge.EVENT_BUS.register(SpellCombatHandler.class);
        }
    }
}
