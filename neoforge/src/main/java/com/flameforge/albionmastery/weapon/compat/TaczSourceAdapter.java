package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.Attribution;
import com.flameforge.albionmastery.weapon.source.HitContext;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

public final class TaczSourceAdapter implements SourceAdapter {

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_TACZ_GUN;
    }

    @Override
    public int order() {
        return 100;
    }

    @Override
    public int attributeOrder() {
        return 600;
    }

    @Nullable
    @Override
    public ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack) {
        return TaczSupport.resolve(stack);
    }

    @Override
    public String catalogName() {
        return "TACZ";
    }

    @Override
    public void catalog(MinecraftServer server, boolean splitMeleeByPack, List<WeaponCatalog.Entry> out) {
        TaczSupport.catalog(out);
    }

    // 子弹自己带着枪的 ID，开枪后换了武器也不会认错
    @Nullable
    @Override
    public Attribution attribute(HitContext hit) {
        ResolvedWeapon gun = TaczSupport.fromBullet(hit.direct());
        return gun == null ? null : Attribution.of(providerId(), gun);
    }

    // 直接命中走 TACZ 自己的命中事件，受伤事件里只有子弹引起的爆炸
    @Override
    public boolean handles(HitContext hit) {
        return TaczSupport.fromBullet(hit.direct()) != null;
    }
}
