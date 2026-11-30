package com.flameforge.albionmastery.platform.fabric;

import com.flameforge.albionmastery.api.MasteryRankChangedCallback;
import com.flameforge.albionmastery.platform.PlatformEvents;
import net.minecraft.server.level.ServerPlayer;

public final class FabricPlatformEvents implements PlatformEvents {

    @Override
    public void postRankChanged(ServerPlayer player, long oldRankXp, long newRankXp, boolean fromGameplay) {
        MasteryRankChangedCallback.EVENT.invoker().onRankChanged(player, oldRankXp, newRankXp, fromGameplay);
    }
}
