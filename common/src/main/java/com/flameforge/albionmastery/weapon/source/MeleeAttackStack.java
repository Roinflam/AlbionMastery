package com.flameforge.albionmastery.weapon.source;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.function.Function;

/**
 * 玩家这一下近战用的是哪件物品。默认是主手。
 *
 * <p>Better Combat 双持时副手也会出招，它只在 {@code Player.attack} 方法体里把主手换成副手，
 * 受伤事件里读到的主手还是主手那件；不经这里取，副手的一刀就会被算到主手武器上。
 */
public final class MeleeAttackStack {

    private static volatile Function<Player, ItemStack> override = player -> null;

    private MeleeAttackStack() {
    }

    /**
     * 只有一个位置，后装的会顶掉先装的。
     *
     * @param provider 正在出招的那件物品；不知道或者就是主手时返回 null
     */
    public static void setOverride(Function<Player, ItemStack> provider) {
        override = provider;
    }

    public static ItemStack of(Player player) {
        ItemStack stack = override.apply(player);
        return stack != null ? stack : player.getMainHandItem();
    }
}
