package com.flameforge.albionmastery.compat.superbwarfare;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.Attribution;
import com.flameforge.albionmastery.weapon.source.HitContext;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

public final class SuperbWarfareSourceAdapter implements SourceAdapter {

    private static final String NAMESPACE = "superbwarfare";

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_SUPERBWARFARE_GUN;
    }

    @Override
    public int order() {
        return 150;
    }

    // 排在 TACZ 子弹之后、原版近战之前；认的是自己的标记、自己的子弹和开火窗口，和别的来源不重叠
    @Override
    public int attributeOrder() {
        return 650;
    }

    @Nullable
    @Override
    public ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack) {
        return SuperbWarfareSupport.resolve(stack);
    }

    @Override
    public String catalogName() {
        return "Superb Warfare";
    }

    @Override
    public boolean catalogFromItems() {
        return true;
    }

    @Nullable
    @Override
    public Attribution attribute(HitContext hit) {
        Entity direct = hit.direct();
        if (direct != null) {
            ResolvedWeapon tagged = SuperbWarfareShots.fromTag(direct);
            if (tagged != null) {
                return Attribution.of(providerId(), tagged);
            }
            // 没赶上开火窗口的子弹（枪覆写了 beforeShoot、不发 ShootEvent），按子弹自己记的枪认
            ResolvedWeapon recorded = SuperbWarfareSupport.fromBulletId(direct);
            if (recorded != null) {
                return Attribution.of(providerId(), recorded);
            }
            // 载具武器打出来的子弹归本来源，但不算任何武器
            return SuperbWarfareSupport.isVehicleBullet(direct) ? Attribution.of(providerId(), null) : null;
        }
        // 激光枪走射线、没有直接实体，只在开火窗口里认
        if (isOwnDamageType(hit.source()) && SuperbWarfareShots.inWindow(hit.attacker())) {
            return Attribution.of(providerId(), SuperbWarfareShots.windowWeapon(hit.attacker()));
        }
        return null;
    }

    // 载具开火不算专精（击杀经验没有伤害源可看，按人判：坐着、刚用载具武器开过火）
    @Override
    public boolean excludeFromHandXp(ItemStack stack, ServerPlayer holder) {
        return SuperbWarfareShots.firingFromVehicle(holder);
    }

    @Override
    public boolean handles(HitContext hit) {
        Attribution attribution = attribute(hit);
        return attribution != null && attribution.weapon() != null;
    }

    static boolean isOwnDamageType(DamageSource source) {
        return source.typeHolder().unwrapKey()
                .map(key -> NAMESPACE.equals(key.location().getNamespace()))
                .orElse(false);
    }
}
