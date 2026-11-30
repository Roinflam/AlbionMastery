package com.flameforge.albionmastery.mixin.fabric.client;

import com.flameforge.albionmastery.client.MasteryAttributeHandler;
import com.flameforge.albionmastery.platform.ClientPlatform;
import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Forge 的 ItemAttributeModifierEvent。不用 Fabric API 的 ModifyItemAttributeModifiersCallback：它只挂在
 * 「物品没有 AttributeModifiers NBT」那条分支上，NBT 写过属性的武器收不到；RETURN 在两条分支汇合之后，和 Forge 事件同位。
 */
@Mixin(ItemStack.class)
public abstract class ItemStackAttributeDisplayMixin {

    @Inject(method = "getAttributeModifiers", at = @At("RETURN"), cancellable = true)
    private void albionmastery$rewriteDisplay(EquipmentSlot slot,
                                              CallbackInfoReturnable<Multimap<Attribute, AttributeModifier>> cir) {
        // 先挡掉绝大多数调用，免得每次都拷表；单人的服务端线程也会走到这里，rewrite 里还会再判一次。
        // 没进世界时也不往下走：客户端入口跑完之前配置还没读，rewrite 一取配置就抛
        if (slot != EquipmentSlot.MAINHAND || !ClientPlatform.get().isClientLogicThread()
                || Minecraft.getInstance().player == null) {
            return;
        }
        // 返回的表可能是物品共用的不可变表，改一份拷贝
        Multimap<Attribute, AttributeModifier> copy = LinkedHashMultimap.create(cir.getReturnValue());
        MasteryAttributeHandler.rewrite((ItemStack) (Object) this, slot, copy, MasteryAttributeHandler.MULTIMAP);
        cir.setReturnValue(copy);
    }
}
