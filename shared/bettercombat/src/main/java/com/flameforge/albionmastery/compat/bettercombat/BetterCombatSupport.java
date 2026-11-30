package com.flameforge.albionmastery.compat.bettercombat;

import net.bettercombat.api.AttackHand;
import net.bettercombat.api.EntityPlayer_BetterCombat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/**
 * Better Combat 不注册武器，只改出招方式：一刀命中几个目标就对每个目标各调一次 {@code Player.attack}，
 * 每次都先经过攻击入口，挥砍记录跟着换目标，所以不会被当成溅射挡掉，这里不用管。
 * 要补的只有双持的副手。
 */
final class BetterCombatSupport {

    private BetterCombatSupport() {
    }

    // getCurrentAttack 只在服务端处理一次出招请求的期间有值，处理完就清掉
    @Nullable
    static ItemStack offHandAttackStack(Player player) {
        if (!(player instanceof EntityPlayer_BetterCombat combat)) {
            return null;
        }
        AttackHand hand = combat.getCurrentAttack();
        return hand != null && hand.isOffHand() ? hand.itemStack() : null;
    }
}
