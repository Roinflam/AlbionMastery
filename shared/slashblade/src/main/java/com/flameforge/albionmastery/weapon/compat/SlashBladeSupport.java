package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import mods.flammpfeil.slashblade.entity.EntityAbstractSummonedSword;
import net.minecraft.world.entity.Entity;
import com.flameforge.albionmastery.weapon.WeaponResolver;

// 可选依赖，本类直接引用拔刀剑的类，调用方必须先确认模组已安装（见 WeaponResolver）
public final class SlashBladeSupport {

    private SlashBladeSupport() {
    }

    // 刀 ID 记在物品的刀状态里（Forge 上是 Capability，Refabricated 是 Cardinal Components，由 SlashBladeStates 各平台取）
    // 取法照拔刀剑 1.9 的 ItemSlashBlade.getBladeId：先看刀状态的翻译键，再看物品标签 bladeState，都没有就用物品注册名；不直接调它，因为 1.8.57 以前没有这个方法
    // 各附属包的物品类（如 srelic:srelic_slashblade）都继承 ItemSlashBlade，所以用 instanceof 判定能一并覆盖
    @Nullable
    public static ResourceLocation bladeId(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof ItemSlashBlade)) {
            return null;
        }
        String key = SlashBladeStates.translationKey(stack);
        if (key.isBlank()) {
            key = tagTranslationKey(stack);
        }
        ResourceLocation id = key.isBlank() ? BuiltInRegistries.ITEM.getKey(stack.getItem()) : parseKey(key);
        if (id == null || id.getPath().isEmpty()) {
            return null;
        }
        return id;
    }

    // 同拔刀剑的 parseBladeID：item.ns.path → ns:path，只换第一个点；它直接截前 5 个字符，过短的键在这里挡掉
    @Nullable
    private static ResourceLocation parseKey(String key) {
        if (key.length() <= LANG_PREFIX_LENGTH) {
            return null;
        }
        String rest = key.substring(LANG_PREFIX_LENGTH);
        int dot = rest.indexOf('.');
        if (dot >= 0) {
            rest = rest.substring(0, dot) + ':' + rest.substring(dot + 1);
        }
        return ResourceLocation.tryParse(rest);
    }

    private static final int LANG_PREFIX_LENGTH = "item.".length();

    // 拔刀剑读这里用的是 getOrCreateTag，这边只读，不给物品补空标签
    private static String tagTranslationKey(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(STATE_TAG)) {
            return "";
        }
        return tag.getCompound(STATE_TAG).getString(TRANSLATION_KEY);
    }

    private static final String STATE_TAG = "bladeState";
    private static final String TRANSLATION_KEY = "translationKey";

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
                ItemStack stack = definition.getBlade();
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
