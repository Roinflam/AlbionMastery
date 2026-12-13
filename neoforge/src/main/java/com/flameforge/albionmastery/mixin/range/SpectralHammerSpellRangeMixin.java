package com.flameforge.albionmastery.mixin.range;

import com.flameforge.albionmastery.weapon.compat.SpellRangeProtection;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

// 只重定向范围、距离用的强度调用，伤害、治疗、时长不动
// 字符串目标加 Pseudo，没装目标模组时由 AlbionMixinPlugin 跳过；目标是模组类，用明文名不用 SRG
@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.spells.evocation.SpectralHammerSpell", remap = false)
public abstract class SpectralHammerSpellRangeMixin {

    @Redirect(method = {"getDepth(ILnet/minecraft/world/entity/LivingEntity;)I",
                    "getRadius(ILnet/minecraft/world/entity/LivingEntity;)I"},
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/spells/evocation/SpectralHammerSpell;getSpellPower(ILnet/minecraft/world/entity/Entity;)F"),
            require = 0, expect = 2)
    private float albionmastery$rangePower(@Coerce Object spell, int spellLevel, Entity caster) {
        return SpellRangeProtection.spellPower((AbstractSpell) spell, spellLevel, caster);
    }
}
