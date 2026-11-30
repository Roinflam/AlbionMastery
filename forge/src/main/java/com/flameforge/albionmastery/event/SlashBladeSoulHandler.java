package com.flameforge.albionmastery.event;

import com.flameforge.albionmastery.compat.slashblade.SlashBladeCombat;
import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 拔刀剑的刀魂事件（1.4.44 起才有）。击杀者由 {@link SlashBladeCombatHandler#onXpDropStart} 先记下，
 * 刀魂事件本身只带刀。
 */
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
