package com.flameforge.albionmastery.event;

import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import net.neoforged.bus.api.SubscribeEvent;

/**
 * 拔刀剑的拔刀技事件。
 */
public final class SlashBladeSlashArtHandler {

    private SlashBladeSlashArtHandler() {
    }

    @SubscribeEvent
    public static void onSlashArt(SlashBladeEvent.PerformSlashArtEvent event) {
        SlashBladeCombatHandler.recordSlashArt(event.isCanceled(), event.getEntityLiving(),
                event.getType(), event.getComboState());
    }
}
