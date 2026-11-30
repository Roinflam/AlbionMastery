package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.Attribution;
import com.flameforge.albionmastery.weapon.source.HitContext;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

public final class BowSourceAdapter implements SourceAdapter {

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_BOW;
    }

    @Override
    public int order() {
        return 800;
    }

    @Override
    public int attributeOrder() {
        return 500;
    }

    @Nullable
    @Override
    public ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack) {
        return BowSupport.isBowOrCrossbow(stack) ? BowSupport.resolve(stack) : null;
    }

    @Nullable
    @Override
    public ResolvedWeapon resolveFallback(ItemStack stack) {
        return BowSupport.resolve(stack);
    }

    @Override
    public boolean catalogFromItems() {
        return true;
    }

    // 箭和三叉戟只认射出去时记下的武器，没记就不算任何武器
    @Nullable
    @Override
    public Attribution attribute(HitContext hit) {
        return hit.direct() instanceof AbstractArrow arrow ? Attribution.of(providerId(), BowSupport.fromArrow(arrow)) : null;
    }

    @Override
    public boolean handles(HitContext hit) {
        return hit.direct() instanceof AbstractArrow arrow && BowSupport.fromArrow(arrow) != null;
    }
}
