package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.rules.TaczRules;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.index.CommonAmmoIndex;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.resource.pojo.data.gun.InaccuracyType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.world.entity.Entity;

/**
 * TACZ 枪械的双端解析支持。
 *
 * <p>只在来源闸门判 TACZ 启用之后才会调到这里（1.1.4 起），版本之间不一样的调用按闸门给的版本档分开。
 */
public final class TaczSupport {

    private TaczSupport() {
    }

    /**
     * 取出物品堆对应的枪械 ID。
     *
     * @param stack 物品堆
     * @return 枪械 ID；不是 TACZ 枪械时返回 null
     */
    @Nullable
    public static ResourceLocation gunId(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        IGun iGun = IGun.getIGunOrNull(stack);
        if (iGun == null) {
            return null;
        }
        ResourceLocation gunId = iGun.getGunId(stack);
        if (gunId == null || gunId.getPath().isEmpty()) {
            return null;
        }
        return gunId;
    }

    /**
     * 查询一把枪的类型。
     *
     * <p>类型取的是枪械索引里的 {@code type} 字段（rifle / sniper / shotgun / smg /
     * mg / pistol / rpg），也就是 TACZ 创造栏分页用的那套分类。任何枪包想在创造栏里
     * 正常显示都必须填这个字段，所以它是跨枪包通用的，不需要为哪个包单独适配。
     *
     * @param gunId 枪械 ID
     * @return 类型标识；查不到时返回 {@link WeaponKeys#TYPE_UNKNOWN}
     */
    public static String gunType(ResourceLocation gunId) {
        try {
            return TimelessAPI.getCommonGunIndex(gunId)
                    .map(CommonGunIndex::getType)
                    .filter(type -> type != null && !type.isBlank())
                    .orElse(WeaponKeys.TYPE_UNKNOWN);
        } catch (Exception | LinkageError exception) {
            return WeaponKeys.TYPE_UNKNOWN;
        }
    }

    /**
     * 把物品堆解析成完整定位。
     *
     * @param stack 物品堆
     * @return 定位结果；不是 TACZ 枪械时返回 null
     */
    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        ResourceLocation gunId = gunId(stack);
        if (gunId == null) {
            return null;
        }
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_TACZ_GUN, gunId, gunType(gunId));
    }

    /** 发枪时附带几组子弹。 */
    private static final int AMMO_STACKS = 2;

    /**
     * 把服务端认得的全部枪列进清单。用的是通用枪械索引，专用服务端上也有。
     *
     * @param out 输出
     */
    public static void catalog(List<WeaponCatalog.Entry> out) {
        for (Map.Entry<ResourceLocation, CommonGunIndex> entry : TimelessAPI.getAllCommonGunIndex()) {
            ResourceLocation gunId = entry.getKey();
            CommonGunIndex index = entry.getValue();
            if (gunId == null || index == null || gunId.getPath().isEmpty()) {
                continue;
            }
            // 类型和 gunType() 取的是同一个字段，这里手上已经有索引，直接用
            String type = index.getType() == null || index.getType().isBlank()
                    ? WeaponKeys.TYPE_UNKNOWN : index.getType();
            ResolvedWeapon weapon = ResolvedWeapon.of(WeaponKeys.PROVIDER_TACZ_GUN, gunId, type);
            out.add(new WeaponCatalog.Entry(weapon, () -> gunItems(gunId, index)));
        }
    }

    /**
     * 一把压满弹匣、膛里有弹的枪，外加两组它用的子弹，拿到就能开火。
     */
    private static List<ItemStack> gunItems(ResourceLocation gunId, CommonGunIndex index) {
        List<ItemStack> items = new ArrayList<>();
        GunData data = index.getGunData();
        int magazine = data == null ? 0 : Math.max(0, data.getAmmoAmount());
        GunItemBuilder builder = GunItemBuilder.create().setId(gunId).setAmmoCount(magazine).setAmmoInBarrel(true);
        if (data != null) {
            // 不设射击模式的话 NBT 里是 UNKNOWN，左键只会提示「射击模式切换失败」，得先手动切一次才能开火
            List<FireMode> modes = data.getFireModeSet();
            if (modes != null && !modes.isEmpty()) {
                builder.setFireMode(modes.get(0));
            }
            // 过热 1.1.5 才有，1.1.4 的 GunData / GunItemBuilder 里没有这两个方法
            if (!isTier(TaczRules.TIER_114)) {
                builder.setHeatData(data.hasHeatData());
            }
        }
        ItemStack gun = builder.build();
        if (gun.isEmpty()) {
            return items;
        }
        items.add(gun);
        ResourceLocation ammoId = data == null ? null : data.getAmmoId();
        if (ammoId == null) {
            return items;
        }
        int stackSize = TimelessAPI.getCommonAmmoIndex(ammoId).map(CommonAmmoIndex::getStackSize).orElse(0);
        for (int i = 0; i < AMMO_STACKS && stackSize > 0; i++) {
            ItemStack ammo = AmmoItemBuilder.create().setId(ammoId).setCount(stackSize).build();
            if (!ammo.isEmpty()) {
                items.add(ammo);
            }
        }
        return items;
    }

    /**
     * 子弹是哪把枪打出来的。子弹自己记着枪的 ID，开枪后换了武器也认得出来。
     *
     * @param direct 伤害的直接来源
     * @return 枪；不是 TACZ 子弹返回 null
     */
    @Nullable
    public static ResolvedWeapon fromBullet(@Nullable Entity direct) {
        if (!(direct instanceof EntityKineticBullet bullet)) {
            return null;
        }
        ResourceLocation gunId = bullet.getGunId();
        if (gunId == null || gunId.getPath().isEmpty()) {
            return null;
        }
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_TACZ_GUN, gunId, gunType(gunId));
    }

    /**
     * 这把枪是不是直接从背包取弹（没有弹匣）。1.1.4 还没有这种枪，{@code IGun} 上也没有这个方法，按「不是」处理。
     */
    public static boolean usesInventoryAmmo(ItemStack stack) {
        if (isTier(TaczRules.TIER_114)) {
            return false;
        }
        IGun gun = IGun.getIGunOrNull(stack);
        return gun != null && gun.useInventoryAmmo(stack);
    }

    /**
     * 散布乘特化倍率。腰射和开镜分两个倍率：TACZ 只有瞄准进度正好满 1 才按「开镜」那档算，
     * 所以开镜途中开的枪吃的是腰射倍率，和游戏里实际用的那档一致。
     * 姿态在这里重新判一次（只看射手当前的姿势和速度），不去抓开火方法的局部变量。
     */
    public static float scaleSpread(LivingEntity shooter, ItemStack stack, float inaccuracy) {
        SpecializationValues values = SpecializationEffects.forStack(shooter, stack);
        if (values.hipSpread() == 1.0D && values.aimSpread() == 1.0D) {
            return inaccuracy;
        }
        double factor = InaccuracyType.getInaccuracyType(shooter) == InaccuracyType.AIM
                ? values.aimSpread() : values.hipSpread();
        return (float) (inaccuracy * factor);
    }

    /**
     * 弹速乘特化倍率。配件缓存里放的是装箱的 Float，原样按 Object 接、按 Object 还。
     */
    public static Object scaleBulletSpeed(LivingEntity shooter, ItemStack stack, Object original) {
        if (!(original instanceof Float speed)) {
            return original;
        }
        double factor = SpecializationEffects.forStack(shooter, stack).bulletSpeed();
        return factor == 1.0D ? original : (Float) (float) (speed * factor);
    }

    /** 最短射击间隔（毫秒），对应 TACZ 自己 RPM 上限 1200。 */
    private static final long MIN_INTERVAL_MS = 50L;

    /**
     * 射击间隔除以射速倍率。下限 50 ms 的来历见 {@code GunFireRateMixin}；原本就比 50 ms 短的不去动它。
     */
    public static long scaleShootInterval(long original, @Nullable LivingEntity shooter, ItemStack gun) {
        if (original <= 0L) {
            return original;
        }
        double factor = SpecializationEffects.forStack(shooter, gun).fireRate();
        if (factor == 1.0D || factor <= 0.0D) {
            return original;
        }
        long scaled = Math.round(original / factor);
        return Math.max(Math.min(original, MIN_INTERVAL_MS), scaled);
    }

    /** 弹匣容量乘特化倍率，至少留 1 发。 */
    public static int scaleMagazine(int original, @Nullable LivingEntity holder, ItemStack stack) {
        SpecializationValues values = SpecializationEffects.forStack(holder, stack);
        if (values.magazine() == 1.0D) {
            return original;
        }
        return Math.max(1, (int) Math.round(original * values.magazine()));
    }

    private static boolean isTier(String tier) {
        return tier.equals(SourceGate.tier(SourceGateRules.TACZ));
    }
}
