package com.flameforge.albionmastery.weapon.compat;

import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/**
 * 掏枪、冲刺的时长是在 TACZ 方法里的 lambda 中读出来的。lambda 的合成方法名带编号，编号随编译器和移植版本错开，
 * 不能拿来定位，所以外层方法进出时在这里记下射手，{@code GunData} 的取值方法只在记着射手时才缩放。
 * 嵌套调用时恢复外层记的那个。
 */
public final class TaczScope {

    private static final ThreadLocal<LivingEntity> DRAW = new ThreadLocal<>();
    private static final ThreadLocal<LivingEntity> SPRINT = new ThreadLocal<>();

    private TaczScope() {
    }

    @Nullable
    public static LivingEntity enterDraw(@Nullable LivingEntity shooter) {
        return swap(DRAW, shooter);
    }

    public static void exitDraw(@Nullable LivingEntity previous) {
        swap(DRAW, previous);
    }

    @Nullable
    public static LivingEntity drawShooter() {
        return DRAW.get();
    }

    @Nullable
    public static LivingEntity enterSprint(@Nullable LivingEntity shooter) {
        return swap(SPRINT, shooter);
    }

    public static void exitSprint(@Nullable LivingEntity previous) {
        swap(SPRINT, previous);
    }

    @Nullable
    public static LivingEntity sprintShooter() {
        return SPRINT.get();
    }

    @Nullable
    private static LivingEntity swap(ThreadLocal<LivingEntity> slot, @Nullable LivingEntity value) {
        LivingEntity previous = slot.get();
        if (value == null) {
            slot.remove();
        } else {
            slot.set(value);
        }
        return previous;
    }
}
