package com.flameforge.albionmastery.compat.pointblank;

import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.platform.PlatformData;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.vicmatskiv.pointblank.entity.ProjectileLike;
import com.vicmatskiv.pointblank.item.AmmoItem;
import com.vicmatskiv.pointblank.item.FireMode;
import com.vicmatskiv.pointblank.item.FireModeInstance;
import com.vicmatskiv.pointblank.item.GunItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Point Blank 的枪：认枪、分类型、列目录、给慢速投射物记枪。
 *
 * <p>它的枪没有枪种字段，类型按枪自己的参数逐条判，命中就停：火箭弹 → 发射器，榴弹 → 榴弹发射器，
 * 一发多颗弹丸 → 霰弹枪，手枪姿势 → 手枪，只能单发且射速低于 200 → 狙击枪，弹匣 100 发以上且能全自动 → 机枪，
 * 用手枪弹且能全自动 → 冲锋枪，其余 → 步枪。
 */
public final class PointBlankSupport {

    public static final String TYPE_ROCKET = "rpg";
    public static final String TYPE_GRENADE = "launcher";
    public static final String TYPE_SHOTGUN = "shotgun";
    public static final String TYPE_PISTOL = "pistol";
    public static final String TYPE_SNIPER = "sniper";
    public static final String TYPE_MG = "mg";
    public static final String TYPE_SMG = "smg";
    public static final String TYPE_RIFLE = "rifle";

    private static final Set<String> ROCKET_AMMO = Set.of("at4_rocket", "javelin_rocket", "smaw_rocket");
    private static final Set<String> GRENADE_AMMO = Set.of("grenade40mm");
    private static final Set<String> PISTOL_AMMO = Set.of("ammo9mm", "ammo45acp", "ammo46", "ammo57");
    private static final String CREATIVE_AMMO = "ammocreative";

    private static final int SNIPER_MAX_RPM = 200;
    private static final int MG_MIN_MAGAZINE = 100;

    /** 慢速投射物上记开火那把枪的键，随实体存盘。 */
    private static final String TAG_GUN = "albionmastery_pointblank_gun";

    // 枪的参数在物品构造时定死，类型只算一次
    private static final Map<Item, String> TYPES = new ConcurrentHashMap<>();

    private PointBlankSupport() {
    }

    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof GunItem gun)) {
            return null;
        }
        return of(gun);
    }

    public static ResolvedWeapon of(GunItem gun) {
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_POINTBLANK_GUN, BuiltInRegistries.ITEM.getKey(gun), typeOf(gun));
    }

    @Nullable
    public static ResolvedWeapon ofItemId(@Nullable ResourceLocation id) {
        if (id == null) {
            return null;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        return item instanceof GunItem gun ? of(gun) : null;
    }

    public static String typeOf(GunItem gun) {
        return TYPES.computeIfAbsent(gun, item -> classify((GunItem) item));
    }

    private static String classify(GunItem gun) {
        boolean pistolAmmo = false;
        String launcher = null;
        for (AmmoItem ammo : gun.getCompatibleAmmo()) {
            if (ammo == null) {
                continue;
            }
            String path = BuiltInRegistries.ITEM.getKey(ammo).getPath();
            if (CREATIVE_AMMO.equals(path)) {
                continue;
            }
            if (GRENADE_AMMO.contains(path)) {
                launcher = TYPE_GRENADE;
            } else if (ROCKET_AMMO.contains(path)) {
                if (launcher == null) {
                    launcher = TYPE_ROCKET;
                }
            } else if (ammo.isHasProjectile() && launcher == null) {
                // 扩展包自带的弹药：打慢速投射物的都算发射器，名字里带 grenade 的算榴弹
                launcher = path.contains("grenade") ? TYPE_GRENADE : TYPE_ROCKET;
            }
            if (PISTOL_AMMO.contains(path)) {
                pistolAmmo = true;
            }
        }
        if (launcher != null) {
            return launcher;
        }
        if (gun.getPelletCount() > 1) {
            return TYPE_SHOTGUN;
        }
        if (gun.getAnimationType() == GunItem.AnimationType.PISTOL) {
            return TYPE_PISTOL;
        }
        boolean auto = false;
        boolean singleOnly = true;
        List<FireModeInstance> modes = gun.getMainFireModes();
        for (FireModeInstance mode : modes) {
            FireMode type = mode.getType();
            if (type == FireMode.AUTOMATIC) {
                auto = true;
            }
            if (type != FireMode.SINGLE) {
                singleOnly = false;
            }
        }
        if (singleOnly && !modes.isEmpty() && gun.getRpm() < SNIPER_MAX_RPM) {
            return TYPE_SNIPER;
        }
        if (auto && baseMagazine(gun, modes) >= MG_MIN_MAGAZINE) {
            return TYPE_MG;
        }
        if (auto && pistolAmmo) {
            return TYPE_SMG;
        }
        return TYPE_RIFLE;
    }

    // 不带配件、不带持枪人时的弹匣，就是枪定义里写的那个数
    private static int baseMagazine(GunItem gun, List<FireModeInstance> modes) {
        if (modes.isEmpty()) {
            return 0;
        }
        try {
            return PointBlankHandling.withoutHolder(() -> gun.getMaxAmmoCapacity(new ItemStack(gun), modes.get(0)));
        } catch (RuntimeException e) {
            return 0;
        }
    }

    public static boolean isEnabled(GunItem gun) {
        return gun.isEnabled();
    }

    public static void catalog(List<WeaponCatalog.Entry> out) {
        for (Item item : Platform.get().items()) {
            if (item instanceof GunItem gun && isEnabled(gun)) {
                out.add(new WeaponCatalog.Entry(of(gun), () -> List.of(new ItemStack(gun))));
            }
        }
    }

    public static boolean isProjectile(@Nullable Entity entity) {
        return entity instanceof ProjectileLike;
    }

    public static void tagProjectile(Entity projectile, GunItem gun) {
        PlatformData.get().entityData(projectile).putString(TAG_GUN, BuiltInRegistries.ITEM.getKey(gun).toString());
    }

    /** 慢速投射物开火时记下的枪；不是本模组记过的投射物返回 null。 */
    @Nullable
    public static ResolvedWeapon fromProjectile(@Nullable Entity entity) {
        if (!isProjectile(entity)) {
            return null;
        }
        CompoundTag data = PlatformData.get().entityData(entity);
        if (!data.contains(TAG_GUN)) {
            return null;
        }
        return ofItemId(ResourceLocation.tryParse(data.getString(TAG_GUN)));
    }

    /** 玩家手上那把指定的枪；两只手都不是返回 null。 */
    @Nullable
    public static ItemStack heldGun(Player player, ResourceLocation gunId) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof GunItem && gunId.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
                return stack;
            }
        }
        return null;
    }
}
