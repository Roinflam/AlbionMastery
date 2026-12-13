package com.flameforge.albionmastery.mixin.range;

import com.flameforge.albionmastery.weapon.compat.SpellRangeProtection;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

// 只重定向范围、距离用的强度调用，伤害、治疗、时长不动
// 字符串目标加 Pseudo，没装目标模组时由 AlbionMixinPlugin 跳过；目标是模组类，用明文名不用 SRG
@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.spells.nature.StompSpell", remap = false)
public abstract class StompSpellRangeMixin {

    @Redirect(method = {"getRange(ILnet/minecraft/world/entity/LivingEntity;)I",
                    "onCast(Lnet/minecraft/world/level/Level;ILnet/minecraft/world/entity/LivingEntity;Lio/redspace/ironsspellbooks/api/spells/CastSource;Lio/redspace/ironsspellbooks/api/magic/MagicData;)V"},
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/spells/nature/StompSpell;getEntityPowerMultiplier(Lnet/minecraft/world/entity/LivingEntity;)F"),
            require = 0, expect = 2)
    private float albionmastery$rangePower(@Coerce Object spell, LivingEntity caster) {
        return SpellRangeProtection.entityPower((AbstractSpell) spell, caster);
    }
}
