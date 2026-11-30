package com.flameforge.albionmastery.compat.spellengine;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.ComboTracker;
import com.flameforge.albionmastery.mastery.spec.SpecKnockback;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * 法术伤害的倍率，乘在 {@code SpellImpacts} 交给 {@code target.hurt} 的数值上，相当于法术本身打得更重，
 * 护甲照常减。和近战同一套：专精加成 × 特化伤害 × 条件倍率 × 暴击 × 连击。法术不发命中经验，只拿击杀经验。
 */
public final class SpellEngineDamage {

    private SpellEngineDamage() {
    }

    public static float scale(SpellEngineFrames.Frame frame, float amount) {
        ServerPlayer player = frame.caster();
        LivingEntity target = frame.target();
        if (amount <= 0.0F || player.isSpectator() || !target.isAlive()) {
            return amount;
        }
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return amount;
        }
        ResolvedWeapon spell = frame.spell();
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        MasteryHelper.Bonus bonus = MasteryHelper.computeBonus(data, spell, snapshot);
        SpecializationValues spec = SpecializationEffects.forData(data, spell, snapshot);
        double multiplier = bonus.multiplier() * spec.damage()
                * SpecializationEffects.conditionalMultiplier(spec, player, target, null)
                * SpecializationEffects.critMultiplier(spec, player.getRandom())
                * ComboTracker.hit(player, target, spec);
        SpecKnockback.mark(target, player.getUUID(), spec.knockback());
        return Math.abs(multiplier - 1.0D) > 1.0E-6D ? (float) (amount * multiplier) : amount;
    }

    // 近战技能的伤害是原版 attack 自己算的，到受伤这一层才乘得上
    public static float onMeleeSkillHurt(LivingEntity victim, DamageSource source, float amount) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return amount;
        }
        SpellEngineFrames.Frame frame = SpellEngineFrames.match(source, victim, player);
        return frame == null || frame.source() != null ? amount : scale(frame, amount);
    }
}
