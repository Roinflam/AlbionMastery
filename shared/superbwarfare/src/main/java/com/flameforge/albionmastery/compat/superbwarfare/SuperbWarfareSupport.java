package com.flameforge.albionmastery.compat.superbwarfare;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import com.atsuishio.superbwarfare.data.gun.GunType;
import com.atsuishio.superbwarfare.entity.projectile.ProjectileEntity;
import com.atsuishio.superbwarfare.item.gun.GunItem;
import com.flameforge.albionmastery.AMIds;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.rules.SuperbWarfareRules;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Superb Warfare 枪械的解析和几样共用的小工具。只在闸门判它启用之后才会调到这里。
 *
 * <p>只用 0.8.9 和 0.8.9.2 两档都有的成员：载具武器的物品类在 0.8.9 叫 {@code VehicleGun}、0.8.9.2 改名
 * {@code VehicleGunItem}，空枪类 0.8.9 还没有，所以排除这几件按注册名认，不按类认。
 */
public final class SuperbWarfareSupport {

    public static final ResourceLocation VEHICLE_GUN = AMIds.of("superbwarfare", "vehicle_gun");

    // 载具武器共用的物品、空枪占位、修理工具（打出来的是修理效果，不是武器）
    private static final Set<ResourceLocation> EXCLUDED = Set.of(
            VEHICLE_GUN,
            AMIds.of("superbwarfare", "empty_gun"),
            AMIds.of("superbwarfare", "repair_tool"));

    private static final String VEHICLE_GUN_DESCRIPTION = "item.superbwarfare.vehicle_gun";

    private static volatile Map<String, Item> byDescriptionId;

    private SuperbWarfareSupport() {
    }

    public static boolean isGun(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof GunItem && !EXCLUDED.contains(itemId(stack.getItem()));
    }

    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        if (!isGun(stack)) {
            return null;
        }
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, itemId(stack.getItem()), gunType(stack));
    }

    public static String gunType(ItemStack stack) {
        try {
            Object type = GunData.from(stack).get(GunProp.GUN_TYPE);
            return type instanceof GunType gunType ? typeKey(gunType) : WeaponKeys.TYPE_UNKNOWN;
        } catch (Exception | LinkageError e) {
            return WeaponKeys.TYPE_UNKNOWN;
        }
    }

    // 沿用 TACZ 的类型键，名字走通用的 albionmastery.type.<键>
    static String typeKey(GunType type) {
        return switch (type) {
            case RIFLE -> "rifle";
            case SNIPER -> "sniper";
            case SHOTGUN -> "shotgun";
            case SMG -> "smg";
            case MACHINE_GUN -> "mg";
            case HANDGUN -> "pistol";
            case DIRECT_LAUNCHER -> "rpg";
            case CURVED_LAUNCHER -> "launcher";
            case SPECIAL -> "special";
        };
    }

    public static ResourceLocation itemId(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    public static boolean isVehicleGun(@Nullable GunData data) {
        return data != null && VEHICLE_GUN.equals(itemId(data.item));
    }

    /**
     * 子弹自己记的枪（{@code ProjectileEntity.gunItemId}，值是枪的翻译键）。只有手持枪的普通子弹记这个，
     * 火箭、榴弹、导弹不记。
     *
     * @return 枪；载具武器打的子弹返回 {@link ResolvedWeapon} 以外的结论，见 {@link #isVehicleBullet}
     */
    @Nullable
    public static ResolvedWeapon fromBulletId(@Nullable Entity direct) {
        if (!(direct instanceof ProjectileEntity bullet)) {
            return null;
        }
        String id = bullet.getGunItemId();
        if (id == null || id.isEmpty() || VEHICLE_GUN_DESCRIPTION.equals(id)) {
            return null;
        }
        Item item = itemByDescriptionId(id);
        return item == null ? null : resolve(new ItemStack(item));
    }

    public static boolean isVehicleBullet(@Nullable Entity direct) {
        return direct instanceof ProjectileEntity bullet && VEHICLE_GUN_DESCRIPTION.equals(bullet.getGunItemId());
    }

    // 翻译键反查物品：注册表在进世界之后就不再变，第一次用到时建一次表
    @Nullable
    private static Item itemByDescriptionId(String descriptionId) {
        Map<String, Item> map = byDescriptionId;
        if (map == null) {
            map = new HashMap<>();
            for (Item item : Platform.get().items()) {
                if (item instanceof GunItem) {
                    map.put(item.getDescriptionId(), item);
                }
            }
            byDescriptionId = map;
        }
        return map.get(descriptionId);
    }

    /** 玩家两只手里注册名是 {@code weaponId} 的那把枪。 */
    @Nullable
    public static ItemStack heldGun(Player player, ResourceLocation weaponId) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (isGun(stack) && weaponId.equals(itemId(stack.getItem()))) {
                return stack;
            }
        }
        return null;
    }

    /** 手感类 Mixin 只在 0.8.9.2 档应用，弹匣倍率也只在那一档真的生效。 */
    public static boolean handlingActive() {
        return SuperbWarfareRules.TIER_08892.equals(SourceGate.tier(SourceGateRules.SUPERB_WARFARE));
    }

    /**
     * 这把枪实际的弹匣容量：枪自己的（含配件）乘特化倍率，和换弹逻辑里用的同一个数。
     *
     * @return 容量；直接从背包取弹的枪（容量不大于 0）返回 0
     */
    public static int magazineCapacity(GunData data, SpecializationValues values) {
        Object raw = data.get(GunProp.MAGAZINE);
        int base = raw instanceof Integer i ? i : 0;
        if (base <= 0) {
            return 0;
        }
        return handlingActive() ? SuperbWarfareHandling.scaleCount(base, values.magazine()) : base;
    }
}
