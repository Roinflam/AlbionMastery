package com.flameforge.albionmastery.compat.superbwarfare;

import com.flameforge.albionmastery.compat.superbwarfare.client.SuperbWarfareGunProvider;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.platform.Services;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;

public final class SuperbWarfareRegistration {

    private SuperbWarfareRegistration() {
    }

    public static void register() {
        if (!SourceGate.isEnabled(SourceGateRules.SUPERB_WARFARE)) {
            return;
        }
        SourceRegistry.register(new SuperbWarfareSourceAdapter());
        if (Platform.get().isClient()) {
            SourceRegistry.registerClient(SuperbWarfareGunProvider::adapter);
        }
        Services.load(SuperbWarfarePlatform.class).registerEvents();
    }
}
