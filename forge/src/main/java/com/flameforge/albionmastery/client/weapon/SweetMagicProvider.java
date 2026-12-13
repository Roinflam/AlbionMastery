package com.flameforge.albionmastery.client.weapon;

import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.flameforge.albionmastery.weapon.compat.SweetMagicSupport;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class SweetMagicProvider implements IWeaponProvider {

    public static final SweetMagicProvider INSTANCE = new SweetMagicProvider();

    private SweetMagicProvider() {
    }

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_SWEETMAGIC;
    }

    @Override
    public boolean isAvailable() {
        return WeaponResolver.isSweetMagicLoaded();
    }

    @Override
    public Component sourceName() {
        return Component.translatable("albionmastery.source.sweetmagic");
    }

    @Override
    public void collect(List<WeaponEntry> out) {
        int sort = 0;
        for (Item registered : Platform.get().items()) {
            ItemStack stack = new ItemStack(registered);
            ResolvedWeapon resolved = SweetMagicSupport.resolve(stack);
            if (resolved == null) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(registered);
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
