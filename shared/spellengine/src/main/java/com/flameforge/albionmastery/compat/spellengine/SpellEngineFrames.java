package com.flameforge.albionmastery.compat.spellengine;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.ArrayDeque;

/**
 * 正在结算的 Spell Engine 法术伤害，一层一次 {@code target.hurt}。法术命中时别的模组跟着打出的
 * 连带伤害也以施法者为攻击者，所以只认栈顶这一层自己的伤害源、自己的目标。
 *
 * <p>不引用 Spell Engine 的类：伤害归属裁决里会问到它，没装 Spell Engine 时也不能出错。
 * 只在服务端主线程用。
 */
public final class SpellEngineFrames {

    /**
     * {@code source} 为 null 的是近战技能：Spell Engine 让施法者对目标走一遍原版 {@code attack}，
     * 伤害源在里面才建出来，这一层认施法者本人对目标的「玩家攻击」。
     */
    public record Frame(ServerPlayer caster, LivingEntity target, @Nullable DamageSource source, ResolvedWeapon spell) {

        boolean covers(DamageSource damage) {
            return source == null
                    ? damage.getDirectEntity() == caster && damage.is(DamageTypes.PLAYER_ATTACK)
                    : source == damage;
        }
    }

    private static final ThreadLocal<ArrayDeque<Frame>> STACK = ThreadLocal.withInitial(ArrayDeque::new);

    private SpellEngineFrames() {
    }

    public static Frame push(ServerPlayer caster, LivingEntity target, @Nullable DamageSource source,
                             ResolvedWeapon spell) {
        Frame frame = new Frame(caster, target, source, spell);
        STACK.get().push(frame);
        return frame;
    }

    public static void pop(Frame frame) {
        if (STACK.get().peek() == frame) {
            STACK.get().pop();
        } else {
            STACK.get().removeFirstOccurrence(frame);
        }
    }

    /**
     * 这一下是不是栈顶那次法术伤害本身。{@code victim} 为 null 时（只按伤害源问的裁决）只比伤害源和攻击者。
     */
    @Nullable
    public static Frame match(DamageSource source, @Nullable LivingEntity victim, ServerPlayer attacker) {
        Frame top = STACK.get().peek();
        if (top == null || top.caster() != attacker || !top.covers(source)) {
            return null;
        }
        return victim == null || victim == top.target() ? top : null;
    }

    public static boolean isCurrent(DamageSource source) {
        Frame top = STACK.get().peek();
        return top != null && top.covers(source);
    }
}
