package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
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

/**
 * 拔刀剑的双端解析支持。
 *
 * <p>拔刀剑是可选依赖，本类直接引用它的类，因此<b>调用方必须先确认该模组已安装</b>
 * （见 {@link com.flameforge.albionmastery.weapon.WeaponResolver}）。
 */
public final class SlashBladeSupport {

    private SlashBladeSupport() {
    }

    /**
     * 取出物品堆对应的刀 ID。
     *
     * <p>拔刀剑把「是哪一把刀」记在物品的 {@code BLADESTATE} Capability 里。取法照拔刀剑 1.9 的
     * {@code ItemSlashBlade.getBladeId} 写：先看刀状态的翻译键，再看物品标签 {@code bladeState}，
     * 都没有就用物品注册名。不直接调它，是因为 1.8.57 以前没有这个方法。
     *
     * <p>各附属包会注册自己的物品类（例如 {@code srelic:srelic_slashblade}），
     * 但都继承自 {@code ItemSlashBlade}，所以用 instanceof 判定能一并覆盖。
     *
     * @param stack 物品堆
     * @return 刀 ID；不是拔刀剑时返回 null
     */
    @Nullable
    public static ResourceLocation bladeId(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof ItemSlashBlade)) {
            return null;
        }
        String key = stack.getCapability(ItemSlashBlade.BLADESTATE).resolve()
                .map(ISlashBladeState::getTranslationKey)
                .orElse("");
        if (key.isBlank()) {
            key = tagTranslationKey(stack);
        }
        ResourceLocation id = key.isBlank() ? BuiltInRegistries.ITEM.getKey(stack.getItem()) : parseKey(key);
        if (id == null || id.getPath().isEmpty()) {
            return null;
        }
        return id;
    }

    /**
     * 和拔刀剑的 {@code parseBladeID} 一样：{@code item.ns.path} → {@code ns:path}，只换第一个点。
     * 它直接截前 5 个字符，过短的键在这里挡掉。
     */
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

    /**
     * 把物品堆解析成完整定位。
     *
     * <p>类型取刀 ID 的<b>命名空间</b>，也就是「这把刀是哪个附属包出的」。
     * 拔刀剑的定义文件里没有通用的分类字段——{@code creativeGroup} 八成的刀都没填，
     * {@code sword_type} 是状态不是分类——命名空间是唯一 100% 覆盖且有意义的维度。
     *
     * @param stack 物品堆
     * @return 定位结果；不是拔刀剑时返回 null
     */
    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        ResourceLocation id = bladeId(stack);
        if (id == null) {
            return null;
        }
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_SLASHBLADE, id, id.getNamespace());
    }

    /**
     * 把全部具名拔刀剑列进清单。拔刀剑的定义是数据包注册表，得从世界里拿。
     *
     * @param out   输出
     * @param level 任意一个服务端世界
     */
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
            // 类型和 resolve() 一样取命名空间
            ResolvedWeapon weapon = ResolvedWeapon.of(WeaponKeys.PROVIDER_SLASHBLADE, id, id.getNamespace());
            out.add(new WeaponCatalog.Entry(weapon, () -> {
                ItemStack stack = definition.getBlade();
                return stack == null ? List.of() : List.of(stack);
            }));
        }
    }

    /**
     * 直接造成伤害的实体算不算拔刀剑打出来的：斩击特效、各种召唤剑、Drive、审判斩，
     * 以及附属包里继承召唤剑的实体。手里拿着刀却用弓射出去的箭不算。
     *
     * @param direct 直接来源
     * @return 算返回 true
     */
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
