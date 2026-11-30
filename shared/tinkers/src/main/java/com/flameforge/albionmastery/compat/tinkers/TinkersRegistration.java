package com.flameforge.albionmastery.compat.tinkers;

import com.flameforge.albionmastery.client.weapon.TinkersClientSource;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.compat.TinkersSourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;

// 匠魂只有判定和清单，没有单独注册的处理器，两个平台登记的东西一样
public final class TinkersRegistration {

    private TinkersRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.TINKERS)) {
            SourceRegistry.register(new TinkersSourceAdapter());
            if (Platform.get().isClient()) {
                SourceRegistry.registerClient(TinkersClientSource::create);
            }
        }
    }
}
