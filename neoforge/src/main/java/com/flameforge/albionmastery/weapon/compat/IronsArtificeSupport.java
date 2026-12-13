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

// 七把枪的物品类都是 GunItem，按铁枪自己的持枪姿势分大类（单手的手枪、双手的长枪），铁枪或附属以后再加枪也自动归对类，不用手写归类表；武器键是物品注册名，改装件存在数据组件里，换改装件不会让经验分家
// 命中靠子弹实体带着的开火那一刻的整份组装结果追到是哪把枪，改装件的爆炸、闪电、魂火的直接来源也是那颗子弹；引用铁枪的类，只能在铁枪装着时碰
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
        // 按注册编号顺序遍历，清单顺序每次启动都一样，也和 1.20.1 的插入顺序一致
        for (Item item : Platform.get().items()) {
            if (!(item instanceof GunItem gun)) {
                continue;
            }
            ResolvedWeapon weapon = ResolvedWeapon.of(WeaponKeys.PROVIDER_IRONS_ARTIFICE,
                    BuiltInRegistries.ITEM.getKey(item), typeOf(gun));
            out.add(new WeaponCatalog.Entry(weapon, () -> gunItems(gun)));
        }
    }

    // 铁枪给枪挂了默认的满弹匣组件，新造出来的枪拿到就能开火
    private static List<ItemStack> gunItems(GunItem gun) {
        List<ItemStack> items = new ArrayList<>();
        items.add(new ItemStack(gun));
        Item bullet = ItemRegistry.BULLET.get();
        for (int i = 0; i < AMMO_STACKS; i++) {
            items.add(new ItemStack(bullet, bullet.getDefaultMaxStackSize()));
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
