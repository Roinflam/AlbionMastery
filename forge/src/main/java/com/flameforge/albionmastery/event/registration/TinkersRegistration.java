package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.weapon.compat.TinkersSourceAdapter;
import com.flameforge.albionmastery.client.weapon.ClientSourceFactories;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;

// 现在没有单独注册的处理器
public final class TinkersRegistration {

    private TinkersRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.TINKERS)) {
            SourceRegistry.register(new TinkersSourceAdapter());
            if (Platform.get().isClient()) {
                SourceRegistry.registerClient(ClientSourceFactories::tinkers);
            }
        }
    }
}
