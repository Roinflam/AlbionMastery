package com.flameforge.albionmastery.compat.superbwarfare.client;

import com.flameforge.albionmastery.client.weapon.ClientSources;
import com.flameforge.albionmastery.client.weapon.IWeaponProvider;
import com.flameforge.albionmastery.client.weapon.WeaponEntry;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareSupport;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.ClientSourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Superb Warfare 枪械清单：遍历物品注册表里的枪，附属包注册的枪一并列入；名字和图标就是物品本身。
 */
public final class SuperbWarfareGunProvider implements IWeaponProvider {

    public static final SuperbWarfareGunProvider INSTANCE = new SuperbWarfareGunProvider();

    private SuperbWarfareGunProvider() {
    }

    public static ClientSourceAdapter adapter() {
        return ClientSources.simple(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, 150, INSTANCE);
    }

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_SUPERBWARFARE_GUN;
    }

    @Override
    public boolean isAvailable() {
        return SourceGate.isEnabled(SourceGateRules.SUPERB_WARFARE);
    }

    @Override
    public Component sourceName() {
        return Component.translatable("albionmastery.source.superbwarfare_gun");
    }

    @Override
    public void collect(List<WeaponEntry> out) {
        if (!isAvailable()) {
            return;
        }
        int sort = 0;
        for (Item item : Platform.get().items()) {
            ItemStack stack = new ItemStack(item);
            ResolvedWeapon weapon = SuperbWarfareSupport.resolve(stack);
            if (weapon == null) {
                continue;
            }
            ResourceLocation id = weapon.weaponId();
            out.add(new WeaponEntry(
                    weapon.weaponKey(),
                    weapon.typeKey(),
                    weapon.overallKey(),
                    id,
                    id.getNamespace(),
                    stack.getHoverName(),
                    weapon.type(),
                    sort++,
                    stack));
        }
    }

    @Override
    public Component typeName(String type) {
        String key = "albionmastery.type." + type;
        return I18n.exists(key) ? Component.translatable(key) : Component.literal(type);
    }
}
