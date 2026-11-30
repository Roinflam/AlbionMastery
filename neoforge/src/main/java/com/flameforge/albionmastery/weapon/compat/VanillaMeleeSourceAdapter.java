package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.Attribution;
import com.flameforge.albionmastery.weapon.source.HitContext;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

public final class VanillaMeleeSourceAdapter implements SourceAdapter {

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_VANILLA_MELEE;
    }

    @Override
    public int order() {
        return 700;
    }

    @Override
    public int attributeOrder() {
        return 700;
    }

    @Nullable
    @Override
    public ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack) {
        return VanillaMeleeSupport.isVanillaMelee(stack) ? VanillaMeleeSupport.resolve(stack) : null;
    }

    // 谁都没认的剑归通用剑类，必须排在所有来源之后：拔刀剑的刀也是 SwordItem
    @Nullable
    @Override
    public ResolvedWeapon resolveFallback(ItemStack stack) {
        return VanillaMeleeSupport.resolve(stack);
    }

    @Override
    public boolean catalogFromItems() {
        return true;
    }

    // 亲手挥出去的一下归主手的近战武器，不管是哪个近战来源的；主手不是近战武器就谁的都不算
    @Nullable
    @Override
    public Attribution attribute(HitContext hit) {
        if (!hit.isMeleeSwing()) {
            return null;
        }
        ResolvedWeapon held = hit.held();
        return Attribution.of(providerId(),
                held != null && WeaponKeys.isMeleeProvider(held.providerId()) ? held : null);
    }
}
