package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.event.IronsArtificeCombatHandler;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.minecraftforge.common.MinecraftForge;

public final class IronsArtificeRegistration {

    private IronsArtificeRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.IRONS_ARTIFICE)) {
            MinecraftForge.EVENT_BUS.register(IronsArtificeCombatHandler.class);
        }
    }
}
