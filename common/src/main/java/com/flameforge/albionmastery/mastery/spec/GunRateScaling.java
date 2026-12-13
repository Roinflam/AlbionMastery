package com.flameforge.albionmastery.mastery.spec;

import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

// 全自动、半自动的射击间隔 TACZ 统一走 GunData.getShootInterval(射手, …)，一个 Mixin 就管住；
// 点射却分散直读 BurstData.getMinInterval() 和 GunData.getBurstShootInterval()，拿不到射手，只能在调用点上改。
// 服务端算冷却的 lambda 是静态的拿不到射手，由外层方法在调用前后把射手登记进来，按线程存（单人世界客户端和服务端两个线程都可能走到）
public final class GunRateScaling {

    // 再快也不低于这个，免得倍率配错时一 tick 打出几十发
    private static final long MIN_INTERVAL_MS = 10L;

    private static final ThreadLocal<LivingEntity> CURRENT_SHOOTER = new ThreadLocal<>();

    private GunRateScaling() {
    }

    public static void enter(@Nullable LivingEntity shooter) {
        CURRENT_SHOOTER.set(shooter);
    }

    public static void exit() {
        CURRENT_SHOOTER.remove();
    }

    @Nullable
    public static LivingEntity current() {
        return CURRENT_SHOOTER.get();
    }

    private static double factor(@Nullable LivingEntity shooter) {
        if (shooter == null) {
            return 1.0D;
        }
        double factor = SpecializationEffects.forStack(shooter, shooter.getMainHandItem()).fireRate();
        return factor > 0.0D ? factor : 1.0D;
    }

    public static double scaleSeconds(@Nullable LivingEntity shooter, double interval) {
        double factor = factor(shooter);
        if (factor == 1.0D || interval <= 0.0D) {
            return interval;
        }
        return Math.max(MIN_INTERVAL_MS / 1000.0D, interval / factor);
    }

    public static long scaleMillis(@Nullable LivingEntity shooter, long interval) {
        double factor = factor(shooter);
        if (factor == 1.0D || interval <= 0L) {
            return interval;
        }
        return Math.max(Math.min(interval, MIN_INTERVAL_MS), Math.round(interval / factor));
    }
}
