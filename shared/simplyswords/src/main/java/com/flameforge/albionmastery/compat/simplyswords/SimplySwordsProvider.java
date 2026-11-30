package com.flameforge.albionmastery.compat.simplyswords;

import com.flameforge.albionmastery.client.weapon.IWeaponProvider;
import com.flameforge.albionmastery.client.weapon.WeaponEntry;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class SimplySwordsProvider implements IWeaponProvider {

    public static final SimplySwordsProvider INSTANCE = new SimplySwordsProvider();

    private SimplySwordsProvider() {
    }

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_SIMPLY_SWORDS;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public Component sourceName() {
        return Component.translatable("albionmastery.source." + providerId());
    }

    @Override
    public void collect(List<WeaponEntry> out) {
        int sort = 0;
        for (Item item : Platform.get().items()) {
            ItemStack stack = new ItemStack(item);
            if (!SimplySwordsSupport.isWeapon(stack)) {
                continue;
            }
            ResolvedWeapon resolved = WeaponResolver.resolve(stack, false);
            if (resolved == null || !providerId().equals(resolved.providerId())) {
                continue;
            }
            out.add(new WeaponEntry(
                    resolved.weaponKey(),
                    resolved.typeKey(),
                    resolved.overallKey(),
                    resolved.weaponId(),
                    resolved.weaponId().getNamespace(),
                    stack.getHoverName(),
                    resolved.type(),
                    sort++,
                    stack));
        }
    }

    @Override
    public Component typeName(String type) {
        return Component.translatableWithFallback("albionmastery.type." + providerId() + "." + type, type);
    }
}
