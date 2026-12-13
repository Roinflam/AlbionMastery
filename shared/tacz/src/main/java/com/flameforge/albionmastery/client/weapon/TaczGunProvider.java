package com.flameforge.albionmastery.client.weapon;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.client.resource.index.ClientGunIndex;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;

import java.util.List;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import com.flameforge.albionmastery.AMIds;
// 枪械清单直接用 TimelessAPI.getAllClientGunIndex()，和创造栏同一份数据，装多少枪包就有多少枪，不用手写配置
public final class TaczGunProvider implements IWeaponProvider {

    public static final TaczGunProvider INSTANCE = new TaczGunProvider();

    private static final String TACZ_MOD_ID = "tacz";

    private static final ResourceLocation MODERN_KINETIC_GUN =
            AMIds.of(TACZ_MOD_ID, "modern_kinetic_gun");

    private TaczGunProvider() {
    }

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_TACZ_GUN;
    }

    @Override
    public boolean isAvailable() {
        return SourceGate.isEnabled(SourceGateRules.TACZ);
    }

    @Override
    public Component sourceName() {
        return Component.translatable("albionmastery.source.tacz_gun");
    }

    @Override
    public void collect(List<WeaponEntry> out) {
        if (!isAvailable()) {
            return;
        }
        for (Map.Entry<ResourceLocation, ClientGunIndex> indexEntry : TimelessAPI.getAllClientGunIndex()) {
            ResourceLocation gunId = indexEntry.getKey();
            ClientGunIndex index = indexEntry.getValue();
            if (gunId == null || index == null || gunId.getPath().isEmpty()) {
                continue;
            }

            String type = index.getType() == null || index.getType().isBlank()
                    ? WeaponKeys.TYPE_UNKNOWN : index.getType();
            ItemStack icon = createIcon(gunId);

            out.add(new WeaponEntry(
                    WeaponKeys.weaponKey(providerId(), gunId),
                    WeaponKeys.typeKey(providerId(), type),
                    WeaponKeys.overallKey(providerId()),
                    gunId,
                    gunId.getNamespace(),
                    resolveDisplayName(icon, index),
                    type,
                    resolveSort(gunId),
                    icon
            ));
        }
    }

    @Override
    public Component typeName(String type) {
        String overrideKey = "albionmastery.type." + type;
        if (I18n.exists(overrideKey)) {
            return Component.translatable(overrideKey);
        }
        // TACZ 自带的类型名，任何枪包都能复用
        String taczKey = "tacz.type." + type + ".name";
        if (I18n.exists(taczKey)) {
            return Component.translatable(taczKey);
        }
        return Component.literal(type);
    }

    // 先走 TACZ 官方的 GunItemBuilder，它按枪械的 item_type 选对物品；失败再手动设 GunId，至少图标不缺
    private static ItemStack createIcon(ResourceLocation gunId) {
        try {
            // 非官方移植版只有带 Provider 的 build，官方 1.2 的无参 build 也就是传 null
            ItemStack stack = GunItemBuilder.create().setId(gunId).build(null);
            if (!stack.isEmpty()) {
                return stack;
            }
        } catch (Exception | LinkageError exception) {
            AmMod.LOGGER.debug("构建枪械图标失败，回退到手动方式: {}", gunId, exception);
        }

        Item item = BuiltInRegistries.ITEM.get(MODERN_KINETIC_GUN);
        // 物品注册表查不到时返回默认值（空气），下面还要再判一次空堆
        if (item == null) {
            return ItemStack.EMPTY;
        }
        ItemStack fallback = new ItemStack(item);
        if (fallback.isEmpty()) {
            return ItemStack.EMPTY;
        }
        IGun iGun = IGun.getIGunOrNull(fallback);
        if (iGun == null) {
            return ItemStack.EMPTY;
        }
        iGun.setGunId(fallback, gunId);
        return fallback;
    }

    private static Component resolveDisplayName(ItemStack icon, ClientGunIndex index) {
        if (!icon.isEmpty()) {
            return icon.getHoverName();
        }
        String name = index.getName();
        if (name != null && !name.isBlank()) {
            return Component.translatable(name);
        }
        return Component.literal("?");
    }

    private static int resolveSort(ResourceLocation gunId) {
        try {
            return TimelessAPI.getCommonGunIndex(gunId).map(CommonGunIndex::getSort).orElse(0);
        } catch (Exception | LinkageError exception) {
            return 0;
        }
    }
}
