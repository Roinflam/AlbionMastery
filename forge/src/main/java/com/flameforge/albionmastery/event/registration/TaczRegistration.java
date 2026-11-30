package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.weapon.compat.TaczSourceAdapter;
import com.flameforge.albionmastery.client.weapon.ClientSourceFactories;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import com.flameforge.albionmastery.event.GunCombatHandler;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.minecraftforge.common.MinecraftForge;

public final class TaczRegistration {

    private TaczRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.TACZ)) {
            SourceRegistry.register(new TaczSourceAdapter());
            if (Platform.get().isClient()) {
                SourceRegistry.registerClient(ClientSourceFactories::tacz);
            }
            MinecraftForge.EVENT_BUS.register(GunCombatHandler.class);
        }
    }
}
