package com.flameforge.albionmastery.event;

import com.flameforge.albionmastery.compat.slashblade.SlashBladeCombat;
import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class SlashBladeSlashArtHandler {

    private SlashBladeSlashArtHandler() {
    }

    @SubscribeEvent
    public static void onSlashArt(SlashBladeEvent.PerformSlashArtEvent event) {
        SlashBladeCombat.recordSlashArt(event.isCanceled(), event.getEntityLiving(),
                event.getType(), event.getComboState());
    }
}
