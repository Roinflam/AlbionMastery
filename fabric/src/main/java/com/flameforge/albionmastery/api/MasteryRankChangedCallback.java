package com.flameforge.albionmastery.api;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.level.ServerPlayer;

/**
 * 玩家的段位经验变了，在服务端主线程触发。参数同 Forge 版的 {@code MasteryRankChangedEvent}；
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

    /** {@code fromGameplay} 为 false 表示变化来自管理指令、改配置等，不是打怪练出来的。 */
    void onRankChanged(ServerPlayer player, long oldRankXp, long newRankXp, boolean fromGameplay);
}
