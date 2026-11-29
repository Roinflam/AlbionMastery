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

public final class IronsArtificeSourceAdapter implements SourceAdapter {

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_IRONS_ARTIFICE;
    }

    @Override
    public int order() {
        return 200;
    }

    // 排在最前：电击弹芯的闪电是原版的间接魔法伤害，直接来源是子弹，先认走就不会让别的来源按伤害类型去猜
    @Override
    public int attributeOrder() {
        return 100;
    }

    @Nullable
    @Override
    public ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack) {
        return IronsArtificeSupport.resolve(stack);
    }

    @Override
    public String catalogName() {
        return "Iron's Arms 'n Artifice";
    }

    @Override
    public void catalog(MinecraftServer server, boolean splitMeleeByPack, List<WeaponCatalog.Entry> out) {
        IronsArtificeSupport.catalog(out);
    }

    @Nullable
    @Override
    public Attribution attribute(HitContext hit) {
        ResolvedWeapon gun = IronsArtificeSupport.fromBullet(hit.direct());
        return gun == null ? null : Attribution.of(providerId(), gun);
    }

    @Override
    public boolean handles(HitContext hit) {
        return IronsArtificeSupport.fromBullet(hit.direct()) != null;
    }
}
