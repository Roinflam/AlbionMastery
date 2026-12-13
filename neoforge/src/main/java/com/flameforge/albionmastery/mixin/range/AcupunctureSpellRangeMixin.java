package com.flameforge.albionmastery.mixin.range;

import com.flameforge.albionmastery.weapon.compat.SpellRangeProtection;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

// 数量是「(4 + 等级) × 法术强度」，只替换 getCount 里这一次强度调用，防止飞针数量被专精强度放大成几倍；伤害照常吃专精加成
// 字符串目标加 Pseudo，没装目标模组时由 AlbionMixinPlugin 跳过，无需编译依赖附属；目标用模组的可读方法名，不用混淆名
@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.spells.blood.AcupunctureSpell", remap = false)
public abstract class AcupunctureSpellRangeMixin {

    @Redirect(method = {"getCount(ILnet/minecraft/world/entity/LivingEntity;)I"},
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/spells/blood/AcupunctureSpell;getSpellPower(ILnet/minecraft/world/entity/Entity;)F"),
            require = 0, expect = 1)
    private float albionmastery$countPower(@Coerce Object spell, int spellLevel, Entity caster) {
        return SpellRangeProtection.spellPower((AbstractSpell) spell, spellLevel, caster);
    }
}
