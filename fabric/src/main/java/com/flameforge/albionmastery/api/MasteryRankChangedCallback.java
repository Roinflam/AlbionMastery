package com.flameforge.albionmastery.api;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.level.ServerPlayer;

/**
 * 玩家的段位经验变了（服务端主线程）。参数和 Forge 版的 {@code MasteryRankChangedEvent} 相同；
 * 段位本身用 {@link MasteryRankApi} 按经验换算。
 */
@FunctionalInterface
public interface MasteryRankChangedCallback {

    Event<MasteryRankChangedCallback> EVENT = EventFactory.createArrayBacked(MasteryRankChangedCallback.class,
            listeners -> (player, oldRankXp, newRankXp, fromGameplay) -> {
                for (MasteryRankChangedCallback listener : listeners) {
                    listener.onRankChanged(player, oldRankXp, newRankXp, fromGameplay);
                }
            });

    /**
     * @param fromGameplay 是不是打怪练出来的（管理指令、改配置等为 false）
     */
    void onRankChanged(ServerPlayer player, long oldRankXp, long newRankXp, boolean fromGameplay);
}
