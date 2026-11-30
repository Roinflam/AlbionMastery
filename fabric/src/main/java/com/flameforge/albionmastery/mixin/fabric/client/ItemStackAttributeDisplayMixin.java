package com.flameforge.albionmastery.mixin.fabric.client;

import com.flameforge.albionmastery.client.MasteryAttributeHandler;
import com.flameforge.albionmastery.platform.ClientPlatform;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;

/**
 * NeoForge 的 ItemAttributeModifierEvent。Fabric API 在 1.21.1 上没有对应的回调；NeoForge 是在两个
 * forEachModifier 里改用补丁出来的 getAttributeModifiers() 再发事件，这里包住同一处取组件的调用。
 * 组件为空时原版退回物品的默认修饰符，改写也从那份起算，返回非空的结果后原版就走组件那条分支。
 */
@Mixin(ItemStack.class)
public abstract class ItemStackAttributeDisplayMixin {

    @WrapOperation(method = {
            "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlotGroup;Ljava/util/function/BiConsumer;)V",
            "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V"},
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;getOrDefault(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;"),
            require = 2, allow = 2)
    private Object albionmastery$rewriteModifiers(ItemStack self, DataComponentType<?> type, Object fallback,
                                                  Operation<Object> original) {
        Object result = original.call(self, type, fallback);
        // 先挡掉绝大多数调用，免得每次都拷表；单人的服务端线程也会走到这里，rewrite 里还会再判一次。
        // 没进世界时也不往下走：客户端入口跑完之前配置还没读，rewrite 一取配置就抛
        if (!(result instanceof ItemAttributeModifiers modifiers) || !ClientPlatform.get().isClientLogicThread()
                || Minecraft.getInstance().player == null) {
            return result;
        }
        ItemAttributeModifiers base = modifiers.modifiers().isEmpty()
                ? self.getItem().getDefaultAttributeModifiers() : modifiers;
        List<ItemAttributeModifiers.Entry> entries = new ArrayList<>(base.modifiers());
        MasteryAttributeHandler.rewrite(self, entries, MasteryAttributeHandler.ENTRY_LIST);
        if (entries.equals(base.modifiers())) {
            return result;
        }
        return new ItemAttributeModifiers(List.copyOf(entries), modifiers.showInTooltip());
    }
}
