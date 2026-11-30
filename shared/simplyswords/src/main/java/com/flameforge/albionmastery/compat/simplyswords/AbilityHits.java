package com.flameforge.albionmastery.compat.simplyswords;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.ComboTracker;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * 独特武器技能伤害的调用记录：SimplySwordsAPI 那几个打伤害的方法执行期间，记下「玩家 + 武器 + 受击方」。
 *
 * <p>它的武器打击类技能用的是 {@code playerAttack(player)}，按伤害源看和亲手挥砍一模一样，
 * 只能靠这份记录认出来。伤害裁决看到攻击者、受击方都对得上的记录，就把这一下记给记录里的武器、走技能伤害，
 * 近战处理器不再算。受击方要对得上：调用期间别的模组以玩家为攻击者打到旁边的目标，不算这把武器的技能。
 */
public final class AbilityHits {

    private static final ThreadLocal<ArrayDeque<Frame>> FRAMES = ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<ArrayDeque<Pending>> PENDING = ThreadLocal.withInitial(ArrayDeque::new);

    private record Pending(Frame frame, int tick) {
    }

    private AbilityHits() {
    }

    public record Frame(ServerPlayer player, ResolvedWeapon weapon, LivingEntity target, float damage) {
    }

    /**
     * 技能打伤害之前调。返回 null 表示这一下与本模组无关（不是玩家放的、武器不是简易刀剑），照原样打。
     * 返回的记录必须交给 {@link #end}。
     */
    @Nullable
    public static Frame begin(@Nullable LivingEntity owner, @Nullable ItemStack stack, @Nullable LivingEntity target,
                              float damage) {
        if (!(owner instanceof ServerPlayer player) || player.isSpectator() || stack == null || target == null) {
            return null;
        }
        ResolvedWeapon weapon = WeaponResolver.resolve(stack);
        if (weapon == null || !WeaponKeys.PROVIDER_SIMPLY_SWORDS.equals(weapon.providerId())) {
            return null;
        }
        float scaled = damage;
        if (damage > 0.0F && target != player && target.isAlive()) {
            scaled = (float) (damage * multiplier(player, weapon, target));
        }
        Frame frame = new Frame(player, weapon, target, scaled);
        FRAMES.get().push(frame);
        return frame;
    }

    public static void end(@Nullable Frame frame) {
        if (frame != null) {
            FRAMES.get().remove(frame);
        }
    }

    /**
     * 不经 SimplySwordsAPI、自己 {@code target.hurt(playerAttack)} 的技能（余烬之刃、余烬鞭刃、星之刃……）：
     * 打之前都会先过 {@code HelperMethods.applyAbilityDamageEnchantments}，在那里按技能伤害缩放并记一条只在本 tick 有效的记录，
     * 随后那次 hurt 由 {@link #find} 认出来。已经在 API 调用里的（API 内部也调它）不再乘。
     */
    public static float onAbilityDamage(@Nullable ItemStack stack, @Nullable Entity target, DamageSource source,
                                        float damage) {
        if (!(source.getDirectEntity() instanceof ServerPlayer player) || source.getEntity() != player
                || !(target instanceof LivingEntity victim)
                || !(source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK))) {
            return damage;
        }
        for (Frame frame : FRAMES.get()) {
            if (frame.player == player && frame.target == victim) {
                return damage;
            }
        }
        Frame frame = begin(player, stack, victim, damage);
        if (frame == null) {
            return damage;
        }
        FRAMES.get().remove(frame);
        ArrayDeque<Pending> pending = PENDING.get();
        int tick = player.server.getTickCount();
        pending.removeIf(p -> p.tick != tick || p.frame.player == player && p.frame.target == victim);
        pending.push(new Pending(frame, tick));
        return frame.damage();
    }

    /** 这一下是不是正在打的某次技能：攻击者、受击方都对得上，从最里层的调用往外找。 */
    @Nullable
    public static Frame find(ServerPlayer attacker, @Nullable LivingEntity victim) {
        if (victim == null) {
            return null;
        }
        for (Iterator<Frame> it = FRAMES.get().iterator(); it.hasNext(); ) {
            Frame frame = it.next();
            if (frame.player == attacker && frame.target == victim) {
                return frame;
            }
        }
        ArrayDeque<Pending> pending = PENDING.get();
        if (pending.isEmpty()) {
            return null;
        }
        int tick = attacker.server.getTickCount();
        for (Pending p : pending) {
            if (p.tick == tick && p.frame.player == attacker && p.frame.target == victim) {
                return p.frame;
            }
        }
        return null;
    }

    public static boolean isAbilityHit(ServerPlayer attacker, @Nullable LivingEntity victim) {
        return find(attacker, victim) != null;
    }

    // 挥砍乘 damage、不乘 abilityDamage；技能反过来。专精加成、看目标和看自己的条件、暴击、连击两边都吃
    private static double multiplier(ServerPlayer player, ResolvedWeapon weapon, LivingEntity target) {
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return 1.0D;
        }
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        MasteryHelper.Bonus bonus = MasteryHelper.computeBonus(data, weapon, snapshot);
        SpecializationValues spec = SpecializationEffects.forData(data, weapon, snapshot);
        return bonus.multiplier() * spec.abilityDamage()
                * SpecializationEffects.conditionalMultiplier(spec, player, target, null)
                * SpecializationEffects.critMultiplier(spec, player.getRandom())
                * ComboTracker.hit(player, target, spec);
    }

    /** 技能冷却乘技能冷却维度；有冷却的技能缩到最后至少还剩 1 tick。 */
    public static int scaleCooldown(int ticks, @Nullable ItemStack stack, @Nullable LivingEntity actor) {
        if (ticks <= 0 || stack == null || stack.isEmpty() || actor == null) {
            return ticks;
        }
        SpecializationValues spec = SpecializationEffects.forStack(actor, stack);
        double factor = spec.abilityCooldown();
        if (Math.abs(factor - 1.0D) < 1.0E-6D) {
            return ticks;
        }
        return Math.max(1, (int) Math.round(ticks * factor));
    }
}
