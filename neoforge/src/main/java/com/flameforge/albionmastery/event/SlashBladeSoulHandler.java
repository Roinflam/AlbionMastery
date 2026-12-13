package com.flameforge.albionmastery.event;

import com.flameforge.albionmastery.compat.slashblade.SlashBladeCombat;
import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import net.neoforged.bus.api.SubscribeEvent;

public final class SlashBladeSoulHandler {

    private SlashBladeSoulHandler() {
    }

    @SubscribeEvent
    public static void onAddProudSoul(SlashBladeEvent.AddProudSoulEvent event) {
        int count = event.getNewCount();
        int scaled = SlashBladeCombat.scaleProudSoul(SlashBladeCombatHandler.soulPlayer(), event.getBlade(), count);
        if (scaled != count) {
            event.setNewCount(scaled);
        }
    }
}
