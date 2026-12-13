package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import io.redspace.irons_artifice.advancement.ShotRecord;
import io.redspace.irons_artifice.damage.DamageSources;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.gun.ArmPoseKind;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.registry.ItemRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

// 七把枪的物品类都是 GunItem，大类照持枪姿势分：单手算手枪、双手算长枪，以后再加的枪不用手写归类表
// 武器键就是物品注册名，改装件在 NBT 里，换改装件不会让经验分家；调用方先问 WeaponResolver.isIronsArtificeLoaded()
public final class IronsArtificeSupport {

    public static final String TYPE_PISTOL = "pistol";

    public static final String TYPE_RIFLE = "rifle";

    private static final int AMMO_STACKS = 2;

    private IronsArtificeSupport() {
    }

    public static boolean isGun(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof GunItem;
    }

    public static String typeOf(GunItem gun) {
        return gun.getGun().armPoseKind() == ArmPoseKind.PISTOL ? TYPE_PISTOL : TYPE_RIFLE;
    }

    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        if (!(stack.getItem() instanceof GunItem gun)) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(gun);
        return id == null ? null : ResolvedWeapon.of(WeaponKeys.PROVIDER_IRONS_ARTIFICE, id, typeOf(gun));
    }

    public static void catalog(List<WeaponCatalog.Entry> out) {
        for (Item registered : Platform.get().items()) {
            if (!(registered instanceof GunItem gun)) {
                continue;
            }
            ResolvedWeapon weapon = ResolvedWeapon.of(WeaponKeys.PROVIDER_IRONS_ARTIFICE,
                    BuiltInRegistries.ITEM.getKey(registered), typeOf(gun));
            out.add(new WeaponCatalog.Entry(weapon, () -> gunItems(gun)));
        }
    }

    // 枪刚造出来时弹匣没写进 NBT，铁枪按满弹匣算，拿到就能开火
    private static List<ItemStack> gunItems(GunItem gun) {
        List<ItemStack> items = new ArrayList<>();
        items.add(new ItemStack(gun));
        Item bullet = ItemRegistry.BULLET.get();
        for (int i = 0; i < AMMO_STACKS; i++) {
            items.add(new ItemStack(bullet, bullet.getMaxStackSize()));
        }
        return items;
    }

    public static boolean isBullet(@Nullable Entity entity) {
        return entity instanceof Bullet;
    }

    // 读档回来的旧子弹身上没有组装结果，返回 null
    @Nullable
    public static ResolvedWeapon fromBullet(@Nullable Entity direct) {
        if (!(direct instanceof Bullet bullet)) {
            return null;
        }
        ShotProfile profile = bullet.getProfile();
        return profile == null || profile.itemStack() == null ? null : resolve(profile.itemStack());
    }

    public static boolean isDirectHit(DamageSource source) {
        return source.is(DamageSources.BULLET_DAMAGE_TYPE);
    }

    // 单发枪每一发都算
    public static boolean isFullMagazineShot(@Nullable Entity direct) {
        ShotRecord record = direct instanceof Bullet bullet ? bullet.getShotRecord() : null;
        return record != null && record.fullMagazine();
    }

    public static boolean hasRicocheted(@Nullable Entity direct) {
        ShotRecord record = direct instanceof Bullet bullet ? bullet.getShotRecord() : null;
        return record != null && record.ricocheted();
    }
}
