package com.flameforge.albionmastery.mastery.spec;

import net.minecraft.world.entity.LivingEntity;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

// 击退事件不知道是谁打的，所以反过来做：战斗处理器在 LivingHurtEvent（早于原版击退）里登记倍率，击退事件来了再按目标取出来乘。
// 原版一次近战有两段击退，都在同一 tick，所以倍率整个 tick 有效、tick 末清空；弱引用表，漏清也不会攥住实体；多线程结算时各线程都会碰，表加了同步
public final class SpecKnockback {

    private static final Map<LivingEntity, Mark> PENDING = Collections.synchronizedMap(new WeakHashMap<>());

    private record Mark(double factor, java.util.UUID attacker) {
    }

    private SpecKnockback() {
    }

    // 攻击者得由调用方给：登记发生在受伤事件里，那时原版还没把「最后一个打它的」更新成这个攻击者；倍率是 1 时顺手摘掉旧登记，免得这一下被上一下的倍率带偏
    public static void mark(LivingEntity target, @javax.annotation.Nullable java.util.UUID attacker, double factor) {
        if (factor == 1.0D) {
            PENDING.remove(target);
        } else {
            PENDING.put(target, new Mark(factor, attacker));
        }
    }

    public static double factorFor(LivingEntity target) {
        // 整个 tick 有效：近战一下有两段击退（受伤那 0.4，再加疾跑、击退附魔、武器击退属性那一段），刀包也是先受伤再按武器数据击退，两段都要缩放。
        // 但只认登记它的那个攻击者：同一 tick 里别人（包括怪）打这个目标时，最后打它的就不是他了，不缩放
        Mark mark = PENDING.get(target);
        if (mark == null) {
            return 1.0D;
        }
        LivingEntity last = target.getLastHurtByMob();
        if (mark.attacker() != null && (last == null || !mark.attacker().equals(last.getUUID()))) {
            return 1.0D;
        }
        return mark.factor();
    }

    public static void clear() {
        if (!PENDING.isEmpty()) {
            PENDING.clear();
        }
    }
}
