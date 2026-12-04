package com.flameforge.albionmastery.mixin.fabric;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.armor.ArmorSpecs;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import javax.annotation.Nullable;

/**
 * 按特化缩放武器的耐久消耗。原版只有带 ServerPlayer 的那个重载里调 processDurabilityChange，
 * 另一个重载把非玩家实体换成 null 再转进来，所以怪物扣耐久时拿不到实体，只对玩家生效。
 * 倍率带小数时按概率取整：每刀扣 1 点、倍率 0.6 时四舍五入永远是 1。
 */
@Mixin(ItemStack.class)
public abstract class ItemStackDurabilityMixin {

    @ModifyArg(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;processDurabilityChange(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;I)I"),
            index = 2, expect = 1, allow = 1)
    private int albionmastery$scaleDurabilityDamage(int amount, @Local(argsOnly = true) @Nullable ServerPlayer player) {
        if (player == null || amount <= 0) {
            return amount;
        }
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        if (!snapshot.enableSpecialization) {
            return amount;
        }
        ItemStack self = (ItemStack) (Object) this;
        ResolvedWeapon weapon = WeaponResolver.resolve(self, snapshot.splitMeleeByPack);
        if (weapon == null) {
            return amount;
        }
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return amount;
        }
        // 防具的特化是全身合起来算的，不按这一件自己的配置
        SpecializationValues values = WeaponKeys.PROVIDER_ARMOR.equals(weapon.providerId())
                ? ArmorSpecs.values(player) : SpecializationEffects.forData(data, weapon, snapshot);
        double factor = values.durability();
        if (factor == 1.0D) {
            return amount;
        }
        double scaled = amount * factor;
        int whole = (int) Math.floor(scaled);
        double fraction = scaled - whole;
        if (fraction > 0.0D && player.getRandom().nextDouble() < fraction) {
            whole++;
        }
        return Math.max(0, whole);
    }
}
