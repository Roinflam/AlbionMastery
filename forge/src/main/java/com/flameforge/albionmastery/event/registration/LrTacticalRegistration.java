package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.weapon.compat.LrTacticalSourceAdapter;
import com.flameforge.albionmastery.client.weapon.ClientSourceFactories;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;

// 现在没有单独注册的处理器
public final class LrTacticalRegistration {

    private LrTacticalRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.LRTACTICAL)) {
            SourceRegistry.register(new LrTacticalSourceAdapter());
            if (Platform.get().isClient()) {
                SourceRegistry.registerClient(ClientSourceFactories::lrTactical);
            }
        }
    }
}
