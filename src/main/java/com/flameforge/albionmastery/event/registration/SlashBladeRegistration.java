package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.event.SlashBladeCombatHandler;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.minecraftforge.common.MinecraftForge;

public final class SlashBladeRegistration {

    private SlashBladeRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.SLASHBLADE)) {
            MinecraftForge.EVENT_BUS.register(SlashBladeCombatHandler.class);
        }
    }
}
