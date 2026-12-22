package com.flameforge.albionmastery.weapon.source;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.function.Function;

// Better Combat 双持时副手也会出招，它只在 Player.attack 方法体里把主手换成副手，受伤事件里读到的主手还是主手那件
// 不经这里取，副手的一刀就会被算到主手武器上
public final class MeleeAttackStack {

    private static volatile Function<Player, ItemStack> override = player -> null;

    private MeleeAttackStack() {
    }

    // 只有一个位置，后装的会顶掉先装的
    public static void setOverride(Function<Player, ItemStack> provider) {
        override = provider;
    }

    public static ItemStack of(Player player) {
        ItemStack stack = override.apply(player);
        return stack != null ? stack : player.getMainHandItem();
    }

    // 长矛按住右键冲锋时可能拿在副手
    public static ItemStack of(Player player, DamageSource source) {
        return MeleeDamage.isModded(source) && player.isUsingItem() ? player.getUseItem() : of(player);
    }
}
