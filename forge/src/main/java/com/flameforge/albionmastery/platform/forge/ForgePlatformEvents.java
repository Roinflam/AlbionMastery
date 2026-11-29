package com.flameforge.albionmastery.platform.forge;

import com.flameforge.albionmastery.api.MasteryRankChangedEvent;
import com.flameforge.albionmastery.platform.PlatformEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;

public final class ForgePlatformEvents implements PlatformEvents {

    @Override
    public void postRankChanged(ServerPlayer player, long oldRankXp, long newRankXp, boolean fromGameplay) {
        MinecraftForge.EVENT_BUS.post(new MasteryRankChangedEvent(player, oldRankXp, newRankXp, fromGameplay));
    }
}
