package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

public final class TinkersSourceAdapter implements SourceAdapter {

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_TCONSTRUCT;
    }

    // 排在拔刀剑之后、通用近战之前：匠魂拔刀的刀要先归拔刀剑，
    // 而匠魂自己的剑、匕首、巨刃被它塞进了原版的 minecraft:swords 标签，不先认走就会被当成通用剑
    @Override
    public int order() {
        return 600;
    }

    @Nullable
    @Override
    public ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack) {
        return TinkersSupport.resolve(stack);
    }

    @Override
    public boolean catalogFromItems() {
        return true;
    }

    @Override
    public ItemStack catalogStack(Item item) {
        return TinkersSupport.displayStack(item);
    }
}
