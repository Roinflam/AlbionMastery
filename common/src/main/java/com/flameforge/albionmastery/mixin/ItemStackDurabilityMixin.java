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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// 耐久扣减最终都走 ItemStack.hurt(amount, random, user)，近战附属和拔刀剑也是，入口缩放 amount 就不用碰两个模组的代码；枪械没有耐久，不动。
// 倍率带小数时概率取整：近战每砍一下扣 1 点，倍率 0.6 四舍五入永远是 1，等于没生效。原版方法，名字会被混淆，不能加 remap = false。
@Mixin(ItemStack.class)
public abstract class ItemStackDurabilityMixin {

    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int albionmastery$scaleDurabilityDamage(int amount, int original, RandomSource random,
                                                    ServerPlayer user) {
        if (user == null || amount <= 0) {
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
        MasteryData data = MasteryHelper.get(user);
        if (data == null) {
            return amount;
        }
        // 防具的特化是全身合起来算的，不按这一件自己的配置
        SpecializationValues values = WeaponKeys.PROVIDER_ARMOR.equals(weapon.providerId())
                ? ArmorSpecs.values(user) : SpecializationEffects.forData(data, weapon, snapshot);
        double factor = values.durability();
        if (factor == 1.0D) {
            return amount;
        }
        double scaled = amount * factor;
        int whole = (int) Math.floor(scaled);
        double fraction = scaled - whole;
        if (fraction > 0.0D && random.nextDouble() < fraction) {
            whole++;
        }
        return Math.max(0, whole);
    }
}
