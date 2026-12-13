package com.flameforge.albionmastery.weapon;

import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;

// 一次解析就把三层键都算好，结算伤害、发经验时不用再各算一遍
public record ResolvedWeapon(String providerId,
                             ResourceLocation weaponId,
                             String type,
                             String weaponKey,
                             String typeKey,
                             String overallKey) {

    public static ResolvedWeapon of(String providerId, ResourceLocation weaponId, String type) {
        String safeType = type == null || type.isBlank() ? WeaponKeys.TYPE_UNKNOWN : type;
        return new ResolvedWeapon(
                providerId,
                weaponId,
                safeType,
                WeaponKeys.weaponKey(providerId, weaponId),
                WeaponKeys.typeKey(providerId, safeType),
                WeaponKeys.overallKey(providerId)
        );
    }

    // 指令里管理员直接敲武器键时用，手上没有这件物品
    // 类型必须由调用方从玩家的武器记录里取，武器键本身不含类型信息
    @Nullable
    public static ResolvedWeapon ofKeys(String weaponKey, String typeKey) {
        int slash = weaponKey.indexOf('/');
        if (slash <= 0 || slash + 1 >= weaponKey.length()) {
            return null;
        }
        ResourceLocation weaponId = ResourceLocation.tryParse(weaponKey.substring(slash + 1));
        if (weaponId == null) {
            return null;
        }
        String providerId = weaponKey.substring(0, slash);
        return new ResolvedWeapon(
                providerId,
                weaponId,
                WeaponKeys.typeOf(typeKey),
                weaponKey,
                typeKey,
                WeaponKeys.overallKey(providerId)
        );
    }
}
