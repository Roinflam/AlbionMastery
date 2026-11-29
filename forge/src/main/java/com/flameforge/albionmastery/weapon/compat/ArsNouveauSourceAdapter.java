package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.mastery.spec.DamageAttribution;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.Attribution;
import com.flameforge.albionmastery.weapon.source.HitContext;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

public final class ArsNouveauSourceAdapter implements SourceAdapter {

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_ARS_NOUVEAU;
    }

    @Override
    public int order() {
        return 1000;
    }

    @Override
    public int attributeOrder() {
        return 400;
    }

    @Nullable
    @Override
    public ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack) {
        return ArsNouveauSupport.resolve(stack);
    }

    @Override
    public boolean spellSource() {
        return true;
    }

    @Nullable
    @Override
    public List<ResolvedWeapon> containerParts(ItemStack stack) {
        return ArsNouveauSupport.isCaster(stack) ? ArsNouveauSupport.resolveAll(stack) : null;
    }

    @Override
    public String catalogName() {
        return "Ars Nouveau";
    }

    @Override
    public void catalog(MinecraftServer server, boolean splitMeleeByPack, List<WeaponCatalog.Entry> out) {
        ArsNouveauSupport.catalog(out);
    }

    // 魔艺的法术伤害源里不带是哪个法术，靠结算期间 ArsCombatHandler 登记的窗口认
    @Nullable
    @Override
    public Attribution attribute(HitContext hit) {
        ResolvedWeapon weapon = DamageAttribution.arsWindowWeapon(hit.attacker(), hit.source());
        return weapon == null ? null : Attribution.of(providerId(), weapon);
    }

    // 加伤在魔艺自己的伤害事件里做，受伤事件里没有它的处理器
    @Override
    public boolean handles(HitContext hit) {
        return false;
    }

    @Override
    public boolean ownsDamageSource(DamageSource source) {
        return ArsNouveauSupport.isSpellDamage(source);
    }
}
