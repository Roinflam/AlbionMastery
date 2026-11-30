package com.flameforge.albionmastery.weapon.compat;

import cn.sh1rocu.slashblade.api.extension.EntityExtension;
import mods.flammpfeil.slashblade.capability.slashblade.CapabilitySlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/**
 * SlashBlade: Refabricated 的取法：刀状态是 Cardinal Components 的物品组件，实体数据由它的 Mixin 挂在
 * {@link EntityExtension} 上（和本模组自己的实体数据不是同一份）。forge 模块有一份同包同名的类。
 */
public final class SlashBladeStates {

    private SlashBladeStates() {
    }

    public static String translationKey(ItemStack stack) {
        return CapabilitySlashBlade.BLADESTATE.maybeGet(stack)
                .map(ISlashBladeState::getTranslationKey)
                .orElse("");
    }

    public static void setTranslationKey(ItemStack stack, String key) {
        CapabilitySlashBlade.BLADESTATE.maybeGet(stack).ifPresent(state -> state.setTranslationKey(key));
    }

    public static CompoundTag persistentData(Entity entity) {
        return ((EntityExtension) entity).sb$getPersistentData();
    }

    public static ResourceLocation noneCombo() {
        return ComboStateRegistry.getId(ComboStateRegistry.NONE);
    }
}
