package com.flameforge.albionmastery.weapon.compat;

import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/**
 * 拔刀剑里两个平台取法不同的几处。fabric 模块有一份同包同名的类，shared/slashblade 编到哪个平台就用哪份。
 */
public final class SlashBladeStates {

    private SlashBladeStates() {
    }

    public static String translationKey(ItemStack stack) {
        return stack.getCapability(ItemSlashBlade.BLADESTATE).resolve()
                .map(ISlashBladeState::getTranslationKey)
                .orElse("");
    }

    public static void setTranslationKey(ItemStack stack, String key) {
        stack.getCapability(ItemSlashBlade.BLADESTATE).ifPresent(state -> state.setTranslationKey(key));
    }

    /** 拔刀剑自己往实体上写数据的地方（击退系数存在这里）。 */
    public static CompoundTag persistentData(Entity entity) {
        return entity.getPersistentData();
    }

    public static ResourceLocation noneCombo() {
        return ComboStateRegistry.NONE.getId();
    }
}
