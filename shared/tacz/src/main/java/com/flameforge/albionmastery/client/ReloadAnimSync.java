package com.flameforge.albionmastery.client;

import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ReloadState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;

// 按实际换弹走多快反算，不按特化算：TACZ 的换弹状态机看 getReloadTime()，别的模组也是把它撑大，最终快慢是各家相乘
// ReloadState.getCountDown() 由撑大过的已过时间算出，每真实 tick 掉多少就等于整条链的加速倍率，隔几 tick 采两次样一除就得倍速
// 开头几 tick 先按本模组自己那份倍率播，采到样再换成真实倍速
// 会碰 TACZ 的类，调用方先确认 TACZ 装了
public final class ReloadAnimSync {

    // 要够长：动作由开始换弹那条包触发，换弹状态是另一条包、要等服务端 tick 完才发，必然晚几 tick 到；等不到就保持开头的估计值
    private static final int MAX_TICKS = 20;

    // 隔太近容易被网络抖动带偏
    private static final int MIN_GAP = 2;

    private static final double MS_PER_TICK = 50.0D;

    // 上下限和 PlayerAnimSpeed 保持一致
    private static final double MIN_SPEED = 0.25D;

    private static final double MAX_SPEED = 4.0D;

    private record Sample(ResourceLocation layerId, @Nullable ReloadState.StateType stateType, long countDown,
                          int ticksLeft, int waited) {
    }

    // 只在客户端线程碰
    private static final Map<UUID, Sample> PENDING = new HashMap<>();

    private ReloadAnimSync() {
    }

    public static void schedule(AbstractClientPlayer player, ResourceLocation layerId) {
        if (player == null || layerId == null) {
            return;
        }
        // 这一刻几乎肯定还没在换弹：动作由开始换弹那条包当场触发，换弹状态要等服务端 tick 完才同步过来
        // 先挂一个基准没建的占位，等状态变成换弹中再开始量
        PENDING.put(player.getUUID(), new Sample(layerId, null, 0L, MAX_TICKS, 0));
    }

    public static void cancel(AbstractClientPlayer player) {
        if (player != null) {
            PENDING.remove(player.getUUID());
        }
    }

    public static void clear() {
        PENDING.clear();
    }

    public static void tick() {
        if (PENDING.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Iterator<Map.Entry<UUID, Sample>> iterator = PENDING.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Sample> entry = iterator.next();
            Player player = minecraft.level == null ? null : minecraft.level.getPlayerByUUID(entry.getKey());
            if (!(player instanceof AbstractClientPlayer client)) {
                iterator.remove();
                continue;
            }
            Sample sample = entry.getValue();
            ReloadState state = reloadStateOf(client);
            ReloadState.StateType now = state == null ? null : state.getStateType();
            if (sample.stateType() == null) {
                if (now != null && now != ReloadState.StateType.NOT_RELOADING) {
                    entry.setValue(new Sample(sample.layerId(), now, state.getCountDown(),
                            sample.ticksLeft() - 1, 0));
                } else if (sample.ticksLeft() <= 1) {
                    iterator.remove();
                } else {
                    entry.setValue(new Sample(sample.layerId(), null, 0L, sample.ticksLeft() - 1, 0));
                }
                continue;
            }
            // 换弹结束了、或者换阶段了（装填 → 收尾，倒计时会跳一下），这次就不量了
            if (now == null || now != sample.stateType()) {
                iterator.remove();
                continue;
            }
            int waited = sample.waited() + 1;
            long dropped = sample.countDown() - state.getCountDown();
            if (waited >= MIN_GAP && dropped > 0L) {
                double speed = dropped / (waited * MS_PER_TICK);
                PlayerAnimSpeed.apply(client, sample.layerId(), Mth.clamp(speed, MIN_SPEED, MAX_SPEED));
                iterator.remove();
                continue;
            }
            if (sample.ticksLeft() <= 1) {
                // 一直没掉（同步包还没到、或者这把枪的这一段根本不走倒计时），保持开头那个估计值
                iterator.remove();
                continue;
            }
            entry.setValue(new Sample(sample.layerId(), sample.stateType(), sample.countDown(),
                    sample.ticksLeft() - 1, waited));
        }
    }

    private static ReloadState reloadStateOf(AbstractClientPlayer player) {
        try {
            IGunOperator operator = IGunOperator.fromLivingEntity(player);
            return operator == null ? null : operator.getSynReloadState();
        } catch (Exception | LinkageError exception) {
            // 别人的枪械数据还没同步过来时可能取不到，量不到就算了，不能让渲染线程挂掉
            return null;
        }
    }
}
