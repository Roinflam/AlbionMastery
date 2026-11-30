package com.flameforge.albionmastery.compat.pointblank.client;

import com.flameforge.albionmastery.client.weapon.IWeaponProvider;
import com.flameforge.albionmastery.client.weapon.WeaponEntry;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.vicmatskiv.pointblank.item.GunItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Point Blank 的枪械清单：物品注册表里的 {@code GunItem}，服务端停用的不列。 */
public final class PointBlankGunProvider implements IWeaponProvider {

    public static final PointBlankGunProvider INSTANCE = new PointBlankGunProvider();

    private PointBlankGunProvider() {
    }

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_POINTBLANK_GUN;
    }

    @Override
    public boolean isAvailable() {
        return SourceGate.isEnabled(SourceGateRules.POINT_BLANK);
    }

    @Override
    public Component sourceName() {
        return Component.translatable("albionmastery.source." + WeaponKeys.PROVIDER_POINTBLANK_GUN);
    }

    @Override
    public void collect(List<WeaponEntry> out) {
        if (!isAvailable()) {
            return;
        }
        int sort = 0;
        for (Item item : Platform.get().items()) {
            if (!(item instanceof GunItem gun) || !gun.isEnabled()) {
                continue;
            }
            ItemStack stack = new ItemStack(gun);
            ResolvedWeapon resolved = WeaponResolver.resolve(stack, false);
            if (resolved == null || !WeaponKeys.PROVIDER_POINTBLANK_GUN.equals(resolved.providerId())) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(gun);
            out.add(new WeaponEntry(
                    resolved.weaponKey(),
                    resolved.typeKey(),
                    resolved.overallKey(),
                    id,
                    id.getNamespace(),
                    stack.getHoverName(),
                    resolved.type(),
                    sort++,
                    stack));
        }
    }

    // 类型键和 TACZ 共用一套名字（步枪、发射器、榴弹发射器……），不带来源段
    @Override
    public Component typeName(String type) {
        return Component.translatableWithFallback("albionmastery.type." + type, type);
    }
}
