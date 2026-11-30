package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;

import javax.annotation.Nullable;

/** 伤害归属的结论。{@code weapon} 为 null 表示这一下归某个来源管，但不算任何武器。 */
public record Attribution(String providerId, @Nullable ResolvedWeapon weapon) {

    public static Attribution of(String providerId, @Nullable ResolvedWeapon weapon) {
        return new Attribution(providerId, weapon);
    }
}
