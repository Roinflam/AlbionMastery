package com.flameforge.albionmastery.client.weapon;

import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.flameforge.albionmastery.weapon.compat.ArmorSupport;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class ArmorProvider implements IWeaponProvider {

    public static final ArmorProvider INSTANCE = new ArmorProvider();

    private ArmorProvider() {
    }

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_ARMOR;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public Component sourceName() {
        return Component.translatable("albionmastery.source.armor");
    }

    @Override
    public void collect(List<WeaponEntry> out) {
        int sort = 0;
        for (Item item : Platform.get().items()) {
            ItemStack stack = new ItemStack(item);
            if (!ArmorSupport.isArmor(stack)) {
                continue;
            }
            ResolvedWeapon resolved = WeaponResolver.resolve(stack, false);
            if (resolved == null || !WeaponKeys.PROVIDER_ARMOR.equals(resolved.providerId())) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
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

    @Override
    public Component typeName(String type) {
        return Component.translatable("albionmastery.type." + providerId() + "." + type);
    }
}
