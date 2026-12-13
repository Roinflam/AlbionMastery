package com.flameforge.albionmastery.mixin;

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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import javax.annotation.Nullable;

// 耐久扣减只剩 hurtAndBreak(int, ServerLevel, LivingEntity, Consumer) 一条路（另两个重载都转调它，近战附属和拔刀剑也走这里）；改 EnchantmentHelper.processDurabilityChange 的第 3 个实参，不在调用前改局部变量：到调用处实参已经压栈，改了不生效
// 倍率带小数时概率取整，不四舍五入：近战每砍一下扣 1 点，倍率 0.6 四舍五入永远是 1，等于没生效；改成 60% 扣 1，长期平均正好 0.6。命中数上下限都是 1，多打上会把倍率乘两遍
@Mixin(ItemStack.class)
public abstract class ItemStackDurabilityMixin {

    @ModifyArg(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;processDurabilityChange(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;I)I"),
            index = 2, expect = 1, allow = 1)
    private int albionmastery$scaleDurabilityDamage(int amount, @Local(argsOnly = true) @Nullable LivingEntity user) {
        if (!(user instanceof ServerPlayer player) || amount <= 0) {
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
