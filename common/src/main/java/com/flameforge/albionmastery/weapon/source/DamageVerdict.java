package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/**
 * 伤害归属裁决：一次伤害只裁一次，各来源的战斗处理器和特化处理器读同一份结论。
 *
 * <p>两样结论分开给：{@link #weapon} 是特化效果认的那件武器，按 {@link SourceAdapter#attributeOrder()}
 * 依次问各来源，第一个表态的说了算；{@link #handledBy} 是某个来源的战斗处理器在这一下上会不会动，
 * 由那个来源自己的 {@link SourceAdapter#handles} 判。
 *
 * <p>只留最近一次的现场：同一 tick 里同一个伤害源、同一个受击方算同一次伤害。受伤事件先后几层监听
 * 拿到的是同一个伤害源对象，跨 tick 不复用，免得别的模组缓存起来反复用的伤害源拿到旧结论。
 */
public final class DamageVerdict {

    @Nullable
    private static HitContext last;
    @Nullable
    private static DamageSource lastSource;
    @Nullable
    private static LivingEntity lastVictim;
    @Nullable
    private static ServerPlayer lastAttacker;
    private static int lastTick;

    private DamageVerdict() {
    }

    public static HitContext of(DamageSource source, @Nullable LivingEntity victim, ServerPlayer attacker) {
        int tick = attacker.server == null ? 0 : attacker.server.getTickCount();
        HitContext hit = last;
        if (hit != null && lastSource == source && lastVictim == victim && lastAttacker == attacker && lastTick == tick) {
            return hit;
        }
        hit = new HitContext(source, victim, attacker);
        last = hit;
        lastSource = source;
        lastVictim = victim;
        lastAttacker = attacker;
        lastTick = tick;
        return hit;
    }

    @Nullable
    public static ResolvedWeapon weapon(DamageSource source, @Nullable LivingEntity victim, ServerPlayer attacker) {
        Attribution attribution = of(source, victim, attacker).attribution();
        return attribution == null ? null : attribution.weapon();
    }

    @Nullable
    public static Attribution attribution(DamageSource source, @Nullable LivingEntity victim, ServerPlayer attacker) {
        return of(source, victim, attacker).attribution();
    }

    public static boolean handledBy(String providerId, DamageSource source, @Nullable LivingEntity victim,
                                    ServerPlayer attacker) {
        return of(source, victim, attacker).handledBy(providerId);
    }

    /** 停服、换世界时丢掉留着的现场，不让它攥着实体不放。 */
    public static void clear() {
        last = null;
        lastSource = null;
        lastVictim = null;
        lastAttacker = null;
    }
}
