package com.flameforge.albionmastery.platform.neoforge;

import com.flameforge.albionmastery.api.MasteryRankChangedEvent;
import com.flameforge.albionmastery.platform.PlatformEvents;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;

public final class NeoForgePlatformEvents implements PlatformEvents {

    @Override
    public void postRankChanged(ServerPlayer player, long oldRankXp, long newRankXp, boolean fromGameplay) {
        NeoForge.EVENT_BUS.post(new MasteryRankChangedEvent(player, oldRankXp, newRankXp, fromGameplay));
    }
}
