package com.flameforge.albionmastery.weapon.compat;

import cn.sh1rocu.slashblade.api.extension.EntityExtension;
import mods.flammpfeil.slashblade.capability.slashblade.CapabilitySlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/**
 * SlashBlade: Refabricated 的取法：刀状态是它自己的物品组件，按需包成 {@link ISlashBladeState}；实体数据由它的
 * Mixin 挂在 {@link EntityExtension} 上（和本模组自己的实体数据不是同一份）。neoforge 模块有一份同包同名的类。
 */
public final class SlashBladeStates {

    private SlashBladeStates() {
    }

    public static String translationKey(ItemStack stack) {
        return CapabilitySlashBlade.getBladeState(stack)
                .map(ISlashBladeState::getTranslationKey)
                .orElse("");
    }

    public static void setTranslationKey(ItemStack stack, String key) {
        CapabilitySlashBlade.getBladeState(stack).ifPresent(state -> state.setTranslationKey(key));
    }

    public static CompoundTag persistentData(Entity entity) {
        return ((EntityExtension) entity).sb$getPersistentData();
    }

    // 它跟的上游 2.0.5 还没有带 HolderLookup.Provider 的重载
    public static ItemStack blade(SlashBladeDefinition definition, HolderLookup.Provider lookup) {
        return definition.getBlade();
    }

    public static ResourceLocation noneCombo() {
        return ComboStateRegistry.getId(ComboStateRegistry.NONE);
    }
}
