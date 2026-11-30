package com.flameforge.albionmastery.weapon.compat;

import mods.flammpfeil.slashblade.capability.slashblade.BladeStateAccess;
import mods.flammpfeil.slashblade.capability.slashblade.BladeStateData;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/**
 * 拔刀剑里各平台取法不同的几处。每个平台模块各有一份同包同名的类，shared/slashblade 编到哪个平台就用哪份。
 */
public final class SlashBladeStates {

    private SlashBladeStates() {
    }

    // 只读；BladeStateAccess.of 在刀上没有组件时会顺手写一个默认组件
    public static String translationKey(ItemStack stack) {
        return BladeStateAccess.getData(stack)
                .map(BladeStateData::translationKey)
                .orElse("");
    }

    public static void setTranslationKey(ItemStack stack, String key) {
        BladeStateAccess.of(stack).ifPresent(state -> state.setTranslationKey(key));
    }

    /** 拔刀剑自己往实体上写数据的地方（击退系数存在这里）。 */
    public static CompoundTag persistentData(Entity entity) {
        return entity.getPersistentData();
    }

    // 2.0.2～2.0.7 没有无参的 getBlade()，带 HolderLookup.Provider 的重载各版都有
    public static ItemStack blade(SlashBladeDefinition definition, HolderLookup.Provider lookup) {
        return definition.getBlade(lookup);
    }

    public static ResourceLocation noneCombo() {
        return ComboStateRegistry.NONE.getId();
    }
}
