package com.flameforge.albionmastery.compat.pointblank;

import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * 手感类特化（换弹、掏枪、散布、射速、弹匣、后坐）的取值，各 Mixin 只管转调。
 *
 * <p>射速、后坐、弹匣三处 Point Blank 不传持枪人。射速、后坐只在客户端算，按本机玩家取；
 * 弹匣在换弹的两个入口（它们带玩家）里记下当前玩家，别处在客户端按本机玩家取，服务端取不到就不改。
 */
public final class PointBlankHandling {

    // 1200 发/分：它的全自动由客户端每帧判间隔，再快服务端也不限，只是手感失真
    private static final int MAX_RPM = 1200;

    @Nullable
    private static Supplier<Player> localPlayer;

    // 只在服务端主线程或客户端主线程上用，进出成对
    private static final ThreadLocal<Holder> HOLDER = ThreadLocal.withInitial(Holder::new);

    private PointBlankHandling() {
    }

    /** 客户端入口登记；返回的是本机玩家，不在客户端主线程上时返回 null。 */
    static void setLocalPlayer(Supplier<Player> supplier) {
        localPlayer = supplier;
    }

    @Nullable
    private static Player localPlayer() {
        Supplier<Player> supplier = localPlayer;
        return supplier == null ? null : supplier.get();
    }

    private static SpecializationValues values(@Nullable LivingEntity holder, ItemStack stack) {
        return holder == null ? SpecializationValues.NEUTRAL : SpecializationEffects.forStack(holder, stack);
    }

    public static long reloadTime(long original, @Nullable LivingEntity holder, ItemStack stack) {
        if (original <= 0L) {
            return original;
        }
        double factor = values(holder, stack).reloadTime();
        return factor == 1.0D ? original : Math.max(1L, Math.round(original * factor));
    }

    public static long drawTime(long original, @Nullable LivingEntity holder, ItemStack stack) {
        if (original <= 0L) {
            return original;
        }
        double factor = values(holder, stack).drawTime();
        return factor == 1.0D ? original : Math.max(1L, Math.round(original * factor));
    }

    public static double spread(double original, @Nullable Player holder, ItemStack stack, boolean aiming) {
        if (original <= 0.0D) {
            return original;
        }
        SpecializationValues values = values(holder, stack);
        double factor = aiming ? values.aimSpread() : values.hipSpread();
        return factor == 1.0D ? original : original * factor;
    }

    public static int rpm(int original, ItemStack stack) {
        if (original <= 0) {
            return original;
        }
        double factor = values(localPlayer(), stack).fireRate();
        if (factor == 1.0D || factor <= 0.0D) {
            return original;
        }
        int scaled = (int) Math.round(original * factor);
        return Math.max(1, Math.min(Math.max(original, MAX_RPM), scaled));
    }

    public static float recoil(float original, ItemStack stack) {
        double factor = values(localPlayer(), stack).recoil();
        return factor == 1.0D ? original : (float) (original * factor);
    }

    public static int magazine(int original, ItemStack stack) {
        // 无限弹匣（创造弹药）用 Integer.MAX_VALUE 表示，别去乘
        if (original <= 0 || original == Integer.MAX_VALUE) {
            return original;
        }
        Holder holder = HOLDER.get();
        if (holder.suppressed > 0) {
            return original;
        }
        LivingEntity entity = holder.entity != null ? holder.entity : localPlayer();
        double factor = values(entity, stack).magazine();
        return factor == 1.0D ? original : Math.max(1, (int) Math.round(original * factor));
    }

    /** 换弹入口：期间取弹匣容量按这个玩家算。 */
    public static int withHolder(@Nullable LivingEntity entity, IntSupplier body) {
        Holder holder = HOLDER.get();
        LivingEntity previous = holder.entity;
        holder.entity = entity;
        try {
            return body.getAsInt();
        } finally {
            holder.entity = previous;
        }
    }

    /** 不带特化的原始值（分类型用的基础弹匣）。 */
    static int withoutHolder(IntSupplier body) {
        Holder holder = HOLDER.get();
        holder.suppressed++;
        try {
            return body.getAsInt();
        } finally {
            holder.suppressed--;
        }
    }

    private static final class Holder {
        @Nullable
        LivingEntity entity;
        int suppressed;
    }
}
