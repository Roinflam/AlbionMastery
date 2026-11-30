package com.flameforge.albionmastery.mixin.spellengine;

import com.flameforge.albionmastery.compat.spellengine.SpellEngineDamage;
import com.flameforge.albionmastery.compat.spellengine.SpellEngineFrames;
import com.flameforge.albionmastery.compat.spellengine.SpellEngineSupport;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.internals.impact.SpellImpacts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 法术伤害唯一的出口是 {@code performImpact} 里那一次 {@code target.hurt}，伤害源只带学派和施法者、不带法术，
 * 所以在这里记下「谁用哪个法术打谁」，倍率也乘在这里。
 */
@Mixin(SpellImpacts.class)
public abstract class SpellImpactsMixin {

    @WrapOperation(
            method = "performImpact(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/spell_engine/api/spell/Spell$Impact;Lnet/spell_engine/internals/SpellExecution$ImpactContext;Ljava/util/Collection;)Z",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
            require = 0)
    private static boolean albionmastery$spellHurt(Entity target, DamageSource source, float amount,
                                                   Operation<Boolean> original,
                                                   @Local(argsOnly = true) Holder<Spell> spell) {
        SpellEngineFrames.Frame frame = SpellEngineSupport.begin(target, source, spell);
        if (frame == null) {
            return original.call(target, source, amount);
        }
        try {
            return original.call(target, source, SpellEngineDamage.scale(frame, amount));
        } finally {
            SpellEngineFrames.pop(frame);
        }
    }
}
