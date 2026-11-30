package com.flameforge.albionmastery.compat.bettercombat;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import net.bettercombat.api.AttackHand;
import net.bettercombat.api.EntityPlayer_BetterCombat;
import net.bettercombat.api.client.AttackRangeExtensions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/**
 * Better Combat 不注册武器，只改出招方式：一刀命中几个目标就对每个目标各调一次 {@code Player.attack}，
 * 每次都先经过攻击入口，挥砍记录跟着换目标，所以不会被当成溅射挡掉，这里不用管。
 * 要补的只有双持的副手和 1.20.1 上的攻击距离。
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

    /**
     * 1.20.1 上它的判定盒只看武器文件里写的距离，不看交互距离属性，距离特化得另外乘进去。
     * 口径和服务端挂交互距离修饰符的那处一样：按主手算，只给吃原版攻击属性的来源。
     */
    static AttackRangeExtensions.Modifier attackRange(AttackRangeExtensions.Context context) {
        return new AttackRangeExtensions.Modifier(reachFactor(context.player()),
                AttackRangeExtensions.Operation.MULTIPLY);
    }

    private static double reachFactor(Player player) {
        MasteryConfig.Snapshot snapshot = SpecializationEffects.snapshotFor(player);
        if (!snapshot.enableSpecialization) {
            return 1.0D;
        }
        ResolvedWeapon weapon = WeaponResolver.resolve(player.getMainHandItem(), snapshot.splitMeleeByPack);
        if (weapon == null) {
            return 1.0D;
        }
        SourceAdapter adapter = SourceRegistry.get(weapon.providerId());
        boolean vanillaMelee = adapter != null ? adapter.usesVanillaMeleeAttributes()
                : WeaponKeys.usesVanillaMeleeAttributes(weapon.providerId());
        if (!vanillaMelee) {
            return 1.0D;
        }
        double reach = SpecializationEffects.forWeapon(player, weapon).reach();
        return reach > 0.0D && Double.isFinite(reach) ? reach : 1.0D;
    }
}
