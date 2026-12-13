package com.flameforge.albionmastery.mastery.spec;

import com.flameforge.albionmastery.config.SpecializationValues;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;

// 层数记在玩家身上不在武器上：换了没有嗜战的武器层数还在，但这把武器吃不到加成（倍率按当前武器的特化算）。
// 只在服务端、只在内存里记
public final class FrenzyTracker {

    public static final int DURATION_TICKS = 160;

    private static final int SWEEP_INTERVAL_TICKS = 200;

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private static int sinceLastSweep;

    private FrenzyTracker() {
    }

    public static void onKill(ServerPlayer player, SpecializationValues values) {
        if (!values.hasFrenzy()) {
            return;
        }
        long now = player.level().getGameTime();
        State state = STATES.computeIfAbsent(player.getUUID(), uuid -> new State());
        if (now > state.expireTick) {
            state.stacks = 0;
        }
        state.stacks = Math.min((int) Math.round(values.frenzyMax()), state.stacks + 1);
        state.expireTick = now + DURATION_TICKS;
    }

    public static double multiplier(ServerPlayer player, SpecializationValues values) {
        if (!values.hasFrenzy()) {
            return 1.0D;
        }
        State state = STATES.get(player.getUUID());
        if (state == null || player.level().getGameTime() > state.expireTick) {
            return 1.0D;
        }
        int stacks = Math.min(state.stacks, (int) Math.round(values.frenzyMax()));
        return 1.0D + stacks * values.frenzyStep();
    }

    public static void tick(long gameTime) {
        if (++sinceLastSweep < SWEEP_INTERVAL_TICKS || STATES.isEmpty()) {
            return;
        }
        sinceLastSweep = 0;
        Iterator<State> iterator = STATES.values().iterator();
        while (iterator.hasNext()) {
            if (gameTime > iterator.next().expireTick) {
                iterator.remove();
            }
        }
    }

    public static void forget(UUID playerId) {
        STATES.remove(playerId);
    }

    public static void clear() {
        STATES.clear();
    }

    private static final class State {

        private int stacks;

        private long expireTick = Long.MIN_VALUE / 2;
    }
}
