package com.flameforge.albionmastery.mixin.range;

import com.flameforge.albionmastery.weapon.compat.SpellRangeProtection;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

// 只替换 getRadius 里已核对的强度调用，防止专精强度扩大范围造成额外负载；伤害、治疗、时长的调用保持原样
// 字符串目标加 Pseudo，没装目标模组时由 AlbionMixinPlugin 跳过，无需编译依赖附属；目标用模组的可读方法名，不用混淆名
@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.spells.nature.AcidOrbSpell", remap = false)
public abstract class AcidOrbSpellRangeMixin {

    @Redirect(method = {"getRadius(ILnet/minecraft/world/entity/LivingEntity;)F"},
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/spells/nature/AcidOrbSpell;getSpellPower(ILnet/minecraft/world/entity/Entity;)F"),
            require = 0, expect = 1)
    private float albionmastery$rangePower(@Coerce Object spell, int spellLevel, Entity caster) {
        return SpellRangeProtection.spellPower((AbstractSpell) spell, spellLevel, caster);
    }
}
