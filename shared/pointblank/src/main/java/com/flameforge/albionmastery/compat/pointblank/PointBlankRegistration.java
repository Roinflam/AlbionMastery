package com.flameforge.albionmastery.compat.pointblank;

import com.flameforge.albionmastery.compat.pointblank.client.PointBlankClient;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;

public final class PointBlankRegistration {

    private PointBlankRegistration() {
    }

    public static void register() {
        if (!SourceGate.isEnabled(SourceGateRules.POINT_BLANK)) {
            return;
        }
        SourceRegistry.register(new PointBlankSourceAdapter());
        if (Platform.get().isClient()) {
            SourceRegistry.registerClient(PointBlankClient::source);
            PointBlankHandling.setLocalPlayer(PointBlankClient::localPlayer);
        }
    }
}
