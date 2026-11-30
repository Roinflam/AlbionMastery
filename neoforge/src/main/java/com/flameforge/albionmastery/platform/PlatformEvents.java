package com.flameforge.albionmastery.platform;

import net.minecraft.server.level.ServerPlayer;

/**
 * 发给别的模组的通知。
 */
public interface PlatformEvents {

    static PlatformEvents get() {
        return Holder.INSTANCE;
    }

    /**
     * 段位经验跨过了门槛（升段或降段）。NeoForge 上发 {@code MasteryRankChangedEvent}，对外的类名和字段不变。
     *
     * @param fromGameplay 打怪练出来的为 true，管理员指令直接改的为 false
     */
    void postRankChanged(ServerPlayer player, long oldRankXp, long newRankXp, boolean fromGameplay);

    final class Holder {
        static final PlatformEvents INSTANCE = Services.load(PlatformEvents.class);

        private Holder() {
        }
    }
}
