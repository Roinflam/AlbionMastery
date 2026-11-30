package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.client.weapon.ClientSourceFactories;
import com.flameforge.albionmastery.event.ArsCombatHandler;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.compat.ArsNouveauSourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import net.neoforged.neoforge.common.NeoForge;

public final class ArsNouveauRegistration {

    private ArsNouveauRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.ARS_NOUVEAU)) {
            SourceRegistry.register(new ArsNouveauSourceAdapter());
            if (Platform.get().isClient()) {
                SourceRegistry.registerClient(ClientSourceFactories::arsNouveau);
            }
            NeoForge.EVENT_BUS.register(ArsCombatHandler.class);
        }
    }
}
