package com.flameforge.albionmastery.client.weapon;

import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.flameforge.albionmastery.weapon.compat.BowSupport;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.List;

public final class BowProvider implements IWeaponProvider {

    public static final BowProvider INSTANCE = new BowProvider();

    private BowProvider() {
    }

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_BOW;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public Component sourceName() {
        return Component.translatable("albionmastery.source.bow");
    }

    @Override
    public void collect(List<WeaponEntry> out) {
        int sort = 0;
        // 按注册编号顺序遍历：遍历序号就是界面上的排列，每次启动必须一样，不能用顺序不稳的哈希表视图
        for (Item item : Platform.get().items()) {
            ItemStack stack = new ItemStack(item);
            if (!BowSupport.isBowOrCrossbow(stack)) {
                continue;
            }
            ResolvedWeapon resolved = WeaponResolver.resolve(stack, false);
            if (resolved == null || !WeaponKeys.PROVIDER_BOW.equals(resolved.providerId())) {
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
