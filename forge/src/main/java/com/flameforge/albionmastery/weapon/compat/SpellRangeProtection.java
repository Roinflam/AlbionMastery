package com.flameforge.albionmastery.weapon.compat;

import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

// 专精只加伤害，不放大范围、距离、挖掘尺寸、生成数量；本体里用强度算尺寸的调用点由 mixin.range 下的 Mixin 改走这里，调原方法期间让强度 Mixin 跳过
// 标记按线程隔离，集成服务端和客户端渲染互不影响；本类含可选模组类型，只由目标模组存在时的 Mixin 调用
public final class SpellRangeProtection {

    private static final ThreadLocal<boolean[]> SUPPRESSED = ThreadLocal.withInitial(() -> new boolean[1]);

    private SpellRangeProtection() {
    }

    public static boolean isSuppressed() {
        return SUPPRESSED.get()[0];
    }

    public static float spellPower(AbstractSpell spell, int spellLevel, @Nullable Entity caster) {
        if (!(caster instanceof Player)) {
            return spell.getSpellPower(spellLevel, caster);
        }
        boolean[] state = SUPPRESSED.get();
        boolean previous = state[0];
        state[0] = true;
        try {
            return spell.getSpellPower(spellLevel, caster);
        } finally {
            state[0] = previous;
        }
    }

    public static float entityPower(AbstractSpell spell, @Nullable LivingEntity caster) {
        if (!(caster instanceof Player)) {
            return spell.getEntityPowerMultiplier(caster);
        }
        boolean[] state = SUPPRESSED.get();
        boolean previous = state[0];
        state[0] = true;
        try {
            return spell.getEntityPowerMultiplier(caster);
        } finally {
            state[0] = previous;
        }
    }
}
