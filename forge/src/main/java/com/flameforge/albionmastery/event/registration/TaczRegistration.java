package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.event.GunCombatHandler;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.minecraftforge.common.MinecraftForge;

/** TACZ 命中、击杀事件的 Forge 订阅；来源本身在 shared 的 {@code compat.tacz.TaczRegistration} 里登记。 */
public final class TaczRegistration {

    private TaczRegistration() {
    }

    public static void register() {
        if (SourceGate.isEnabled(SourceGateRules.TACZ)) {
            MinecraftForge.EVENT_BUS.register(GunCombatHandler.class);
        }
    }
}
