package com.flameforge.albionmastery.compat.spellengine;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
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

    public record Frame(ServerPlayer caster, LivingEntity target, DamageSource source, ResolvedWeapon spell) {
    }

    private static final ArrayDeque<Frame> STACK = new ArrayDeque<>();

    private SpellEngineFrames() {
    }

    public static Frame push(ServerPlayer caster, LivingEntity target, DamageSource source, ResolvedWeapon spell) {
        Frame frame = new Frame(caster, target, source, spell);
        STACK.push(frame);
        return frame;
    }

    public static void pop(Frame frame) {
        if (STACK.peek() == frame) {
            STACK.pop();
        } else {
            STACK.removeFirstOccurrence(frame);
        }
    }

    /**
     * 这一下是不是栈顶那次法术伤害本身。{@code victim} 为 null 时（只按伤害源问的裁决）只比伤害源和攻击者。
     */
    @Nullable
    public static Frame match(DamageSource source, @Nullable LivingEntity victim, ServerPlayer attacker) {
        Frame top = STACK.peek();
        if (top == null || top.source() != source || top.caster() != attacker) {
            return null;
        }
        return victim == null || victim == top.target() ? top : null;
    }

    public static boolean isCurrent(DamageSource source) {
        Frame top = STACK.peek();
        return top != null && top.source() == source;
    }
}
