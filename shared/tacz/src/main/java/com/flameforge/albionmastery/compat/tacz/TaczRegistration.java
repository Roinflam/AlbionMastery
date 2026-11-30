package com.flameforge.albionmastery.compat.tacz;

import com.flameforge.albionmastery.client.weapon.TaczClientSource;
import com.flameforge.albionmastery.entry.AmEntry;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.compat.TaczSourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;

/** TACZ 两个平台共用的登记；命中、击杀事件的订阅在各平台的薄入口里。 */
public final class TaczRegistration {

    private TaczRegistration() {
    }

    public static void register() {
        if (!SourceGate.isEnabled(SourceGateRules.TACZ)) {
            return;
        }
        SourceRegistry.register(new TaczSourceAdapter());
        if (Platform.get().isClient()) {
            SourceRegistry.registerClient(TaczClientSource::create);
        }
        AmEntry.addDealtModifier(TaczGunCombat::onExplosionHurt);
    }
}
