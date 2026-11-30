package com.flameforge.albionmastery.compat.slashblade;

import com.flameforge.albionmastery.client.weapon.SlashBladeClientSource;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.compat.SlashBladeSourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;

/** 拔刀剑两个平台共用的登记；拔刀剑事件和原版事件的订阅在各平台的薄入口里。 */
public final class SlashBladeRegistration {

    private SlashBladeRegistration() {
    }

    public static void register() {
        if (!SourceGate.isEnabled(SourceGateRules.SLASHBLADE)) {
            return;
        }
        SourceRegistry.register(new SlashBladeSourceAdapter());
        if (Platform.get().isClient()) {
            SourceRegistry.registerClient(SlashBladeClientSource::create);
        }
    }
}
