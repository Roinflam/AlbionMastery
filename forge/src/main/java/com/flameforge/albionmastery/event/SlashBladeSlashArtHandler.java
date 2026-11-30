package com.flameforge.albionmastery.event;

import com.flameforge.albionmastery.compat.slashblade.SlashBladeCombat;
import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 拔刀剑 1.9 起的拔刀技事件。
 */
public final class SlashBladeSlashArtHandler {

    private SlashBladeSlashArtHandler() {
    }

    @SubscribeEvent
    public static void onSlashArt(SlashBladeEvent.PerformSlashArtEvent event) {
        SlashBladeCombat.recordSlashArt(event.isCanceled(), event.getEntityLiving(),
                event.getType(), event.getComboState());
    }
}
