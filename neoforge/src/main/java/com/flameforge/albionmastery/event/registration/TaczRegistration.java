package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.client.weapon.ClientSources;
import com.flameforge.albionmastery.event.GunCombatHandler;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.compat.TaczSourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import net.neoforged.neoforge.common.NeoForge;

public final class TaczRegistration {

    private TaczRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.TACZ)) {
            SourceRegistry.register(new TaczSourceAdapter());
            if (Platform.get().isClient()) {
                SourceRegistry.registerClient(ClientSources::tacz);
            }
            NeoForge.EVENT_BUS.register(GunCombatHandler.class);
        }
    }
}
