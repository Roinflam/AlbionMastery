package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import mods.flammpfeil.slashblade.entity.EntityAbstractSummonedSword;
import net.minecraft.world.entity.Entity;
import com.flameforge.albionmastery.weapon.WeaponResolver;

import net.minecraft.core.registries.BuiltInRegistries;
// 可选依赖，本类直接引用拔刀剑的类，调用方必须先确认模组已安装（见 WeaponResolver）
public final class SlashBladeSupport {

    private SlashBladeSupport() {
    }

    // 不调 ItemSlashBlade.getBladeId：它经 BladeStateAccess.of 取状态，刀上没有组件时会顺手写入一个默认组件；这里在提示框、HUD、受伤判定里调得很频繁，客户端还会翻背包，写物品会让本地物品堆和服务端对不上，所以改用只读的 BladeStateAccess.getData，取值顺序同 getBladeId
    // 组件缺失或翻译键为空时再读 custom_data 下的 bladeState.translationKey：1.20.1 把刀状态存在物品标签 bladeState 里，升级存档时原版的组件化修复把认不得的标签整体挪进 custom_data，读这里能让旧档里的刀认回原来的刀 ID，专精经验记到同一个节点上；只读，不替拔刀剑迁移
    @Nullable
    public static ResourceLocation bladeId(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof ItemSlashBlade)) {
            return null;
        }
        ResourceLocation id = parseKey(SlashBladeStates.translationKey(stack));
        if (id == null) {
            id = parseKey(legacyTranslationKey(stack));
        }
        if (id == null) {
            id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        }
        if (id == null || id.getPath().isEmpty()) {
            return null;
        }
        return id;
    }

    // parseBladeID 直接截掉前 5 个字符（item.），过短的键先挡掉，免得抛异常
    @Nullable
    private static ResourceLocation parseKey(@Nullable String key) {
        if (key == null || key.isBlank() || key.length() <= LANG_PREFIX_LENGTH) {
            return null;
        }
        return ItemSlashBlade.parseBladeID(key);
    }

    private static final int LANG_PREFIX_LENGTH = 5;

    private static String legacyTranslationKey(ItemStack stack) {
        CustomData legacy = stack.get(DataComponents.CUSTOM_DATA);
        if (legacy == null || !legacy.contains(LEGACY_STATE_KEY)) {
            return "";
        }
        return legacy.copyTag().getCompound(LEGACY_STATE_KEY).getString(LEGACY_TRANSLATION_KEY);
    }

    private static final String LEGACY_STATE_KEY = "bladeState";

    private static final String LEGACY_TRANSLATION_KEY = "translationKey";

    // 类型取刀 ID 的命名空间：定义文件里没有通用的分类字段，命名空间是唯一全覆盖且有意义的维度
    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        ResourceLocation id = bladeId(stack);
        if (id == null) {
            return null;
        }
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_SLASHBLADE, id, id.getNamespace());
    }

    // 拔刀剑的定义是数据包注册表，得从世界里拿
    public static void catalog(List<WeaponCatalog.Entry> out, Level level) {
        Registry<SlashBladeDefinition> registry = SlashBlade.getSlashBladeDefinitionRegistry(level);
        if (registry == null) {
            return;
        }
        // 2.0.2～2.0.7 没有无参的 getBlade()，带 HolderLookup.Provider 的重载各版都有
        HolderLookup.Provider lookup = level.registryAccess();
        for (SlashBladeDefinition definition : registry) {
            if (definition == null) {
                continue;
            }
            ResourceLocation id = definition.getName();
            if (id == null || id.getPath().isEmpty()) {
                continue;
            }
            ResolvedWeapon weapon = ResolvedWeapon.of(WeaponKeys.PROVIDER_SLASHBLADE, id, id.getNamespace());
            out.add(new WeaponCatalog.Entry(weapon, () -> {
                ItemStack stack = SlashBladeStates.blade(definition, lookup);
                return stack == null ? List.of() : List.of(stack);
            }));
        }
    }

    // 手里拿着刀却用弓射出去的箭不算
    public static boolean isBladeEntity(@Nullable Entity direct) {
        if (direct == null) {
            return false;
        }
        if (direct instanceof EntityAbstractSummonedSword) {
            return true;
        }
        ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType());
        return typeId != null && WeaponResolver.SLASHBLADE_MOD_ID.equals(typeId.getNamespace());
    }
}
