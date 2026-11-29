package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.Attribution;
import com.flameforge.albionmastery.weapon.source.HitContext;
import com.flameforge.albionmastery.weapon.source.KillXpGroup;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

public final class SweetMagicSourceAdapter implements SourceAdapter {

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_SWEETMAGIC;
    }

    @Override
    public int order() {
        return 500;
    }

    @Override
    public int attributeOrder() {
        return 200;
    }

    @Nullable
    @Override
    public ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack) {
        return SweetMagicSupport.resolve(stack);
    }

    @Override
    public boolean catalogFromItems() {
        return true;
    }

    @Nullable
    @Override
    public Attribution attribute(HitContext hit) {
        ResolvedWeapon magic = magicWeapon(hit);
        return magic == null ? null : Attribution.of(providerId(), magic);
    }

    @Override
    public boolean handles(HitContext hit) {
        return magicWeapon(hit) != null;
    }

    @Nullable
    private static ResolvedWeapon magicWeapon(HitContext hit) {
        return SweetMagicSupport.isMagicDamage(hit.source())
                ? SweetMagicSupport.weaponFor(hit.attacker(), hit.source()) : null;
    }

    // 手里拿的是法杖，真正在练的是它当前选中的那张魔法卷轴；主副手各一组，副手按副手比例
    @Override
    public void killXpGroups(ServerPlayer killer, double offhandRatio, List<KillXpGroup> out) {
        ResolvedWeapon mainMagic = SweetMagicSupport.selectedMagic(killer, killer.getMainHandItem());
        ResolvedWeapon offMagic = SweetMagicSupport.selectedMagic(killer, killer.getOffhandItem());
        out.add(new KillXpGroup(mainMagic == null ? List.of() : List.of(mainMagic), 1.0D));
        out.add(new KillXpGroup(offMagic == null ? List.of() : List.of(offMagic), offhandRatio));
    }
}
