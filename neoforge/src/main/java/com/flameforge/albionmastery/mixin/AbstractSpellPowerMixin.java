package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.weapon.compat.IronsSpellsSupport;
import com.flameforge.albionmastery.weapon.compat.SpellRangeProtection;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 乘在铁魔法本体法术的「法术强度」上（附属法术的专精倍率只在受伤事件里乘伤害）；范围 Mixin 进入保护上下文时跳过，防止伤害倍率扩张实体搜索范围、方块遍历和粒子尺寸
// 两个源头都挂：getSpellPower（大多数法术的伤害、治疗、控制时长和提示框数字）和 getEntityPowerMultiplier（另一批法术自己按等级算基础值再乘它）；两个方法各自独立算，不会叠成双倍
// 不只在伤害事件里乘：治疗和控制时长吃不到加成，提示框数字也不变，玩家看着「伤害 12」实际打出 16
// 只对玩家施法者生效；目标是铁魔法的类，不参与 SRG 映射，remap = false；没装铁魔法时 AlbionMixinPlugin 直接跳过这个 Mixin
@Mixin(value = AbstractSpell.class, remap = false)
public abstract class AbstractSpellPowerMixin {

    @Inject(method = "getSpellPower(ILnet/minecraft/world/entity/Entity;)F", at = @At("RETURN"),
            cancellable = true, require = 0, expect = 1)
    private void albionmastery$applyMastery(int spellLevel, Entity caster,
                                            CallbackInfoReturnable<Float> callbackInfo) {
        albionmastery$scale(caster, callbackInfo);
    }

    // 方法有 2 个返回点（施法者为 null 时提前返回配置倍率是其一），每个各算一次命中
    @Inject(method = "getEntityPowerMultiplier(Lnet/minecraft/world/entity/LivingEntity;)F", at = @At("RETURN"),
            cancellable = true, require = 0, expect = 2)
    private void albionmastery$applyMasteryToEntityMultiplier(LivingEntity caster,
                                                              CallbackInfoReturnable<Float> callbackInfo) {
        albionmastery$scale(caster, callbackInfo);
    }

    private void albionmastery$scale(Entity caster, CallbackInfoReturnable<Float> callbackInfo) {
        if (SpellRangeProtection.isSuppressed() || !(caster instanceof Player player)) {
            return;
        }
        AbstractSpell spell = (AbstractSpell) (Object) this;
        // 附属法术不乘：它们用强度算范围、召唤数量的地方没核过，倍率改在受伤事件里只乘伤害
        if (!IronsSpellsSupport.scalesSpellPower(spell)) {
            return;
        }
        double multiplier = IronsSpellsSupport.powerMultiplier(player, spell);
        if (multiplier != 1.0D) {
            callbackInfo.setReturnValue((float) (callbackInfo.getReturnValueF() * multiplier));
        }
    }
}
