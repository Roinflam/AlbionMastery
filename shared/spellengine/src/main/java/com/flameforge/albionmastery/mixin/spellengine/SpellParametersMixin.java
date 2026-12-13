package com.flameforge.albionmastery.mixin.spellengine;

import com.flameforge.albionmastery.compat.spellengine.SpellEngineSupport;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.internals.SpellParameters;
import net.spell_engine.internals.casting.SpellCast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 施法时间只注 getCastTimeDetails：getCastDuration 只给提示框用，施法流程不调它
// 冷却只注三个参数的那个：两个参数的委托给它，两个都注会在玩家身上乘两遍
@Mixin(SpellParameters.class)
public abstract class SpellParametersMixin {

    @Inject(method = "getCastTimeDetails(Lnet/minecraft/world/entity/LivingEntity;Lnet/spell_engine/api/spell/Spell;)Lnet/spell_engine/internals/casting/SpellCast$Duration;",
            at = @At("RETURN"), cancellable = true, require = 0)
    private static void albionmastery$scaleCastTime(LivingEntity caster, Spell spell,
                                                    CallbackInfoReturnable<SpellCast.Duration> cir) {
        SpellCast.Duration duration = cir.getReturnValue();
        if (duration == null || duration.length() <= 0) {
            return;
        }
        double factor = SpellEngineSupport.castTimeFactor(caster, spell);
        if (factor == 1.0D || factor <= 0.0D) {
            return;
        }
        // speed 是施法动作的播放倍速，跟着长度反过来调，动作和读条才对得上
        int length = Math.max(1, (int) Math.round(duration.length() * factor));
        cir.setReturnValue(new SpellCast.Duration((float) (duration.speed() / factor), length));
    }

    @Inject(method = "getCooldownDuration(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;Lnet/minecraft/world/item/ItemStack;)F",
            at = @At("RETURN"), cancellable = true, require = 0)
    private static void albionmastery$scaleCooldown(LivingEntity caster, Holder<Spell> spell, ItemStack weapon,
                                                    CallbackInfoReturnable<Float> cir) {
        float cooldown = cir.getReturnValueF();
        if (cooldown <= 0.0F) {
            return;
        }
        double factor = SpellEngineSupport.cooldownFactor(caster, spell);
        if (factor != 1.0D) {
            cir.setReturnValue((float) (cooldown * factor));
        }
    }
}
