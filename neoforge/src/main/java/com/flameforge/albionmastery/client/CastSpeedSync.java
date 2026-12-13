package com.flameforge.albionmastery.client;

import com.flameforge.albionmastery.mastery.spec.SpecVisualAttributes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

// 开始吟唱的包比属性更新包先到，收到吟唱包那一帧读到的还是上次施法的倍速，所以记一笔，接下来几 tick 按属性重挂
// 双重施法的引导时间额外乘了只有服务端知道的配置系数，同样要等属性到
public final class CastSpeedSync {

    // 属性包最迟下一 tick 到，多留的是给服务端卡顿的余量
    private static final int RETRY_TICKS = 3;

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    // baseline 是记这一笔时属性上的值：属性还没变说明新值还没到，别拿旧值去盖
    private record Pending(ResourceLocation layerId, int ticksLeft, double baseline) {
    }

    private CastSpeedSync() {
    }

    public static void schedule(AbstractClientPlayer caster, ResourceLocation layerId) {
        if (caster != null && layerId != null) {
            PENDING.put(caster.getUUID(), new Pending(layerId, RETRY_TICKS,
                    SpecVisualAttributes.of(caster, SpecVisualAttributes.CAST_SPEED)));
        }
    }

    public static void cancel(UUID casterId) {
        if (casterId != null) {
            PENDING.remove(casterId);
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
        Iterator<Map.Entry<UUID, Pending>> iterator = PENDING.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Pending> entry = iterator.next();
            Player player = minecraft.level == null ? null : minecraft.level.getPlayerByUUID(entry.getKey());
            if (!(player instanceof AbstractClientPlayer client)) {
                iterator.remove();
                continue;
            }
            Pending pending = entry.getValue();
            double current = SpecVisualAttributes.of(client, SpecVisualAttributes.CAST_SPEED);
            // 属性还是记这一笔时的值，说明新值还在路上：这时挂上去会把本机刚算准的倍速换成上次施法留下的旧值
            if (Math.abs(current - pending.baseline()) > 1.0E-6D) {
                PlayerAnimSpeed.apply(client, pending.layerId(), current);
                iterator.remove();
                continue;
            }
            if (pending.ticksLeft() <= 1) {
                iterator.remove();
            } else {
                entry.setValue(new Pending(pending.layerId(), pending.ticksLeft() - 1, pending.baseline()));
            }
        }
    }
}
