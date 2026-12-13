package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.compat.SweetMagicSupport;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import sweetmagic.init.item.magic.BaseMagicItem;

// getUseMF 是这张魔法的基础法力价、getMaxRecastTime 是基础冷却，模组后面的各种减耗（附魔、药水、装备）都在这两个数上算，所以在这里乘，「够不够放」的判断、实际扣除和挂上去的冷却才一致
// 只在施法窗口开着时生效（见 SweetMagicCastMixin）：那一刻才知道是谁在放；窗口没开（比如翻看提示）原样返回；目标是甜蜜魔法的类，remap = false
@Mixin(value = BaseMagicItem.class, remap = false)
public abstract class SweetMagicCostMixin {

    @ModifyReturnValue(method = "getUseMF", at = @At("RETURN"), require = 0)
    private int albionmastery$useMF(int original) {
        double factor = albionmastery$values().manaCost();
        if (original <= 0 || factor == 1.0D) {
            return original;
        }
        return Math.max(0, (int) Math.round(original * factor));
    }

    @ModifyReturnValue(method = "getMaxRecastTime", at = @At("RETURN"), require = 0)
    private int albionmastery$maxRecastTime(int original) {
        double factor = albionmastery$values().spellCooldown();
        if (original <= 0 || factor == 1.0D) {
            return original;
        }
        return Math.max(0, (int) Math.round(original * factor));
    }

    private SpecializationValues albionmastery$values() {
        Player caster = SweetMagicSupport.castingPlayer();
        if (caster == null) {
            return SpecializationValues.NEUTRAL;
        }
        ResolvedWeapon weapon = SweetMagicSupport.resolve(new ItemStack((Item) (Object) this));
        return weapon == null ? SpecializationValues.NEUTRAL
                : SpecializationEffects.forWeapon(caster, weapon);
    }
}
