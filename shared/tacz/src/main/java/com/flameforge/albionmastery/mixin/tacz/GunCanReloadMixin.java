package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// canReload 拿当前弹药和弹匣容量比大小，用的是原始容量；扩容弹匣把上限从 30 提到 60 后不改这里，装到 30 发就被判成已满、再按不动换弹键，表现为扩容了但装不满
// 这个方法带 LivingEntity 参数，正好是需要的玩家上下文
@Mixin(value = AbstractGunItem.class)
public abstract class GunCanReloadMixin {

    @ModifyExpressionValue(
            method = "canReload(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tacz/guns/util/AttachmentDataUtils;getAmmoCountWithAttachment"
                            + "(Lnet/minecraft/world/item/ItemStack;"
                            + "Lcom/tacz/guns/resource/pojo/data/gun/GunData;)I"
            ),
            require = 0, expect = 1
    )
    private int albionmastery$applyMagazineSpec(int original, LivingEntity entity, ItemStack stack) {
        SpecializationValues values = SpecializationEffects.forStack(entity, stack);
        if (values.magazine() == 1.0D) {
            return original;
        }
        return Math.max(1, (int) Math.round(original * values.magazine()));
    }
}
