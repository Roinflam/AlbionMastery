package com.flameforge.albionmastery.platform;

import net.minecraft.server.level.ServerPlayer;

public interface PlatformEvents {

    static PlatformEvents get() {
        return Holder.INSTANCE;
    }

    // Forge 上发 MasteryRankChangedEvent，对外的类名和字段不能变
    void postRankChanged(ServerPlayer player, long oldRankXp, long newRankXp, boolean fromGameplay);

    final class Holder {
        static final PlatformEvents INSTANCE = Services.load(PlatformEvents.class);

        private Holder() {
        }
    }
}
