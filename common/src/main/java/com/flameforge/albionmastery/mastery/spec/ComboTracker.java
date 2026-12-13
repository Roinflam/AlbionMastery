package com.flameforge.albionmastery.mastery.spec;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;

// 只在服务端、只在内存里记：连击是几秒钟的事，服务端重启清零没人在意。
// 返回的倍率按本次命中之前已叠起来的层数算，第一下永远是 1.0，否则「连击」成了「无条件加成」。
// 一个 tick 最多叠一层：同一 tick 对同一目标的多次命中（霰弹弹丸、穿透、多段法术）共用第一次的倍率。
public final class ComboTracker {

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private static final int MAX_TARGETS = 16;

    private static final int SWEEP_INTERVAL_TICKS = 200;

    private static int sinceLastSweep = 0;

    private ComboTracker() {
    }

    // 特化没有连击时不记录也不加成，直接返回 1.0，免得给每个玩家都白挂一条状态
    public static double hit(ServerPlayer player, LivingEntity target, SpecializationValues values) {
        if (!values.hasCombo()) {
            return 1.0D;
        }
        long now = player.level().getGameTime();
        int window = MasteryConfig.COMMON.comboWindowTicks.get();
        int max = (int) Math.round(values.comboMax());

        State state = STATES.computeIfAbsent(player.getUUID(), uuid -> new State());
        // 每个目标各叠各的：原版剑的横扫、霰弹、穿透、范围斩一下会打到好几个目标，
        // 按「换了目标就清零」的话，主目标每一刀都被清掉，连击永远叠不起来
        Stack stack = state.targets.get(target.getId());
        if (stack != null && now == stack.lastHitTick) {
            // 同一 tick 里对同一目标的多次命中（霰弹的每颗弹丸、穿透、多段法术）算作「一下」：吃同一个倍率、不额外叠层，
            // 否则一发 12 颗弹丸的霰弹，第一枪就把 10 层连击叠满了
            return stack.tickMultiplier;
        }
        if (stack == null || now - stack.lastHitTick > window) {
            if (state.targets.size() >= MAX_TARGETS) {
                state.targets.values().removeIf(old -> now - old.lastHitTick > window);
            }
            stack = new Stack();
            state.targets.put(target.getId(), stack);
        }
        double multiplier = 1.0D + stack.stacks * values.comboStep();
        stack.lastHitTick = now;
        stack.tickMultiplier = multiplier;
        stack.stacks = Math.min(max, stack.stacks + 1);
        state.lastHitTick = now;
        return multiplier;
    }

    // 记录本来就少，不是每 tick 都遍历，200 tick 扫一次足够
    public static void tick(long gameTime) {
        if (++sinceLastSweep < SWEEP_INTERVAL_TICKS) {
            return;
        }
        sinceLastSweep = 0;
        if (STATES.isEmpty()) {
            return;
        }
        long window = MasteryConfig.COMMON.comboWindowTicks.get();
        Iterator<State> iterator = STATES.values().iterator();
        while (iterator.hasNext()) {
            if (gameTime - iterator.next().lastHitTick > window) {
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

        private final Map<Integer, Stack> targets = new HashMap<>();

        private long lastHitTick = Long.MIN_VALUE / 2;
    }

    private static final class Stack {

        private int stacks = 0;

        private long lastHitTick = Long.MIN_VALUE / 2;

        private double tickMultiplier = 1.0D;
    }
}
