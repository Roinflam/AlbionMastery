package com.flameforge.albionmastery.client;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

// Mixin、提示文本、属性改写都要查物品当前的专精加成，集中一份实现，免得几处算法漂移。
public final class MasteryClientBonus {

    private MasteryClientBonus() {
    }

    public static double multiplierFor(ItemStack stack) {
        MasteryHelper.Bonus bonus = bonusFor(stack);
        if (bonus == null) {
            return 1.0D;
        }
        // 显示用的倍率把特化的伤害倍率也乘进去：重型弹药 3 倍不显示在枪的伤害数字上，玩家会以为没生效
        net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
        double spec = player == null ? 1.0D
                : com.flameforge.albionmastery.mastery.spec.SpecializationEffects.forStack(player, stack).damage();
        return bonus.multiplier() * spec;
    }

    @Nullable
    public static MasteryHelper.Bonus bonusFor(ItemStack stack) {
        ResolvedWeapon weapon = resolve(stack);
        if (weapon == null) {
            return null;
        }
        return bonusFor(weapon);
    }

    public static MasteryHelper.Bonus bonusFor(ResolvedWeapon weapon) {
        MasteryConfig.Snapshot snapshot = ClientMasteryCache.snapshot();
        return MasteryHelper.computeBonus(ClientMasteryCache.data(), weapon, snapshot);
    }

    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        // 客户端一律按服务端下发的快照解析，保证类型键和服务端算出来的完全一致
        return WeaponResolver.resolve(stack, ClientMasteryCache.snapshot().splitMeleeByPack);
    }
}
