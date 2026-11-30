package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.weapon.compat.SweetMagicSourceAdapter;
import com.flameforge.albionmastery.client.weapon.ClientSourceFactories;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import com.flameforge.albionmastery.event.CommonEventHandler;
import com.flameforge.albionmastery.event.SweetMagicCombatHandler;
import com.flameforge.albionmastery.weapon.compat.SweetMagicSupport;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.minecraftforge.common.MinecraftForge;

public final class SweetMagicRegistration {

    private SweetMagicRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.SWEETMAGIC)) {
            SourceRegistry.register(new SweetMagicSourceAdapter());
            if (Platform.get().isClient()) {
                SourceRegistry.registerClient(ClientSourceFactories::sweetMagic);
            }
            MinecraftForge.EVENT_BUS.register(SweetMagicCombatHandler.class);
            CommonEventHandler.addTickEndTask(SweetMagicSupport::endCast);
        }
    }
}
