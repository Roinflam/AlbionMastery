package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.Attribution;
import com.flameforge.albionmastery.weapon.source.HitContext;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

public final class SlashBladeSourceAdapter implements SourceAdapter {

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_SLASHBLADE;
    }

    @Override
    public int order() {
        return 400;
    }

    @Override
    public int attributeOrder() {
        return 800;
    }

    @Nullable
    @Override
    public ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack) {
        return SlashBladeSupport.resolve(stack);
    }

    @Override
    public String catalogName() {
        return "SlashBlade";
    }

    @Override
    public void catalog(MinecraftServer server, boolean splitMeleeByPack, List<WeaponCatalog.Entry> out) {
        SlashBladeSupport.catalog(out, server.overworld());
    }

    // 斩击特效、召唤剑、Drive、审判斩：主手还得是拔刀剑，剑飞在半路换成枪就不吃枪的特化
    @Nullable
    @Override
    public Attribution attribute(HitContext hit) {
        if (!isBladeHit(hit)) {
            return null;
        }
        return Attribution.of(providerId(), hit.heldIs(providerId()) ? hit.held() : null);
    }

    @Override
    public boolean handles(HitContext hit) {
        return (hit.isMeleeSwing() || isBladeHit(hit)) && hit.heldIs(providerId());
    }

    private static boolean isBladeHit(HitContext hit) {
        Entity direct = hit.direct();
        return direct != null && direct != hit.attacker() && SlashBladeSupport.isBladeEntity(direct);
    }
}
