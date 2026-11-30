package com.flameforge.albionmastery.compat.superbwarfare;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

/**
 * 手感类特化：各 Mixin 包住对 {@code GunData.get(GunProp)} 的调用后转到这里，按属性改返回值。
 *
 * <p>{@code GunData.get} 本身带缓存、拿不到持枪人，所以不在它身上改，只在手上有实体的调用点改。
 * 属性的原始值是装箱的 Integer / Double，原样按 Object 进、按 Object 出；不是本模组关心的属性直接放过。
 */
public final class SuperbWarfareHandling {

    // 拉栓的开始（GunData.startBolt）拿不到人，由外层 FireKeyMessage.handleGunBolt 把人登记进来
    private static final ThreadLocal<Player> BOLTING = new ThreadLocal<>();

    private SuperbWarfareHandling() {
    }

    static SpecializationValues values(@Nullable Entity shooter, GunData data) {
        if (!(shooter instanceof LivingEntity living)) {
            return SpecializationValues.NEUTRAL;
        }
        return SpecializationEffects.forStack(living, data.stack);
    }

    /** 换弹里的各段时长（弹匣式两段，逐发装填的准备、每发、收尾）乘同一个倍率，段与段的先后关系不变。 */
    private static boolean isReloadTime(GunProp<?, ?> prop) {
        return prop == GunProp.NORMAL_RELOAD_TIME || prop == GunProp.EMPTY_RELOAD_TIME
                || prop == GunProp.PREPARE_TIME || prop == GunProp.PREPARE_EMPTY_TIME
                || prop == GunProp.PREPARE_LOAD_TIME || prop == GunProp.PREPARE_AMMO_LOAD_TIME
                || prop == GunProp.ITERATIVE_TIME || prop == GunProp.ITERATIVE_AMMO_LOAD_TIME
                || prop == GunProp.FINISH_TIME;
    }

    /** 换弹、装填这一侧（{@code GunEventHandler}、{@code GunData} 里带实体的方法）读到的属性。 */
    public static Object reloadSide(GunProp<?, ?> prop, Object original, @Nullable Entity shooter, GunData data) {
        if (prop == GunProp.MAGAZINE) {
            return scaleMagazine(original, values(shooter, data));
        }
        if (isReloadTime(prop)) {
            return scaleTicks(original, values(shooter, data).reloadTime());
        }
        return original;
    }

    public static Object scaleMagazine(Object original, SpecializationValues values) {
        // 0 和负数表示直接从背包取弹，不能被乘成 1
        if (!(original instanceof Integer count) || count <= 0 || values.magazine() == 1.0D) {
            return original;
        }
        return scaleCount(count, values.magazine());
    }

    public static int scaleCount(int count, double factor) {
        return Math.max(1, (int) Math.round(count * factor));
    }

    // 时长按 tick 计，0 表示这一段不存在，保持 0
    private static Object scaleTicks(Object original, double factor) {
        if (!(original instanceof Integer ticks) || ticks <= 0 || factor == 1.0D) {
            return original;
        }
        return Math.max(1, (int) Math.round(ticks * factor));
    }

    private static Object scaleDouble(Object original, double factor) {
        if (!(original instanceof Double value) || factor == 1.0D) {
            return original;
        }
        return value * factor;
    }

    public static void beginBolt(Player player) {
        BOLTING.set(player);
    }

    public static void endBolt() {
        BOLTING.remove();
    }

    public static Object boltTime(GunProp<?, ?> prop, Object original, GunData data) {
        Player player = BOLTING.get();
        if (prop != GunProp.BOLT_ACTION_TIME || player == null) {
            return original;
        }
        return scaleTicks(original, values(player, data).boltTime());
    }

    /** 开火后的枪身后坐（把人往后推）和枪声半径，服务端 {@code GunItem} 里读。 */
    public static Object shotSide(GunProp<?, ?> prop, Object original, @Nullable Entity shooter, GunData data) {
        if (prop == GunProp.RECOIL) {
            return scaleDouble(original, values(shooter, data).recoil());
        }
        if (prop == GunProp.SOUND_RADIUS) {
            return scaleDouble(original, values(shooter, data).gunVolume());
        }
        return original;
    }

    /** 客户端开火、镜头后坐读到的属性：射速、后坐（推人和镜头上下左右的抖动）。 */
    public static Object clientSide(GunProp<?, ?> prop, Object original, Player player, GunData data) {
        if (prop == GunProp.RPM) {
            if (!(original instanceof Integer rpm) || rpm <= 0) {
                return original;
            }
            double factor = values(player, data).fireRate();
            return factor == 1.0D || factor <= 0.0D ? original : scaleCount(rpm, factor);
        }
        if (prop == GunProp.RECOIL || prop == GunProp.RECOIL_X || prop == GunProp.RECOIL_Y) {
            return scaleDouble(original, values(player, data).recoil());
        }
        return original;
    }

    /**
     * 客户端算出来的目标散布乘特化倍率。腰射、开镜两个倍率按开镜进度插值，和它自己把开镜散布率按开镜进度
     * 插进去的算法一致；算好的散布随开火包发给服务端，服务端用这个数生成弹道。
     */
    public static double spread(double spread, Player player, GunData data, double zoomProgress) {
        SpecializationValues values = values(player, data);
        if (values.hipSpread() == 1.0D && values.aimSpread() == 1.0D) {
            return spread;
        }
        double t = Math.max(0.0D, Math.min(1.0D, zoomProgress));
        return spread * (values.hipSpread() + (values.aimSpread() - values.hipSpread()) * t);
    }
}
