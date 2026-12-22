package com.flameforge.albionmastery.event;

import com.flameforge.albionmastery.weapon.source.DamageVerdict;
import com.flameforge.albionmastery.weapon.source.MeleeAttackStack;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.ComboTracker;
import com.flameforge.albionmastery.mastery.spec.SpecKnockback;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.flameforge.albionmastery.mastery.spec.DamageAttribution;

// lrtactical 没有暴露服务端伤害事件（MeleePreAttackEvent 是纯客户端的），所以挂在减伤前的受伤入口，靠「伤害的直接来源就是玩家本人」锁定近战命中；
// 弹丸、投掷物、爆炸的直接来源不是玩家，枪械弹丸不会被重复放大。Forge 上用 LivingHurtEvent 不用 LivingDamageEvent，
// 是为了让加成在护甲减伤之前生效，等同于武器伤害变高，不是无视护甲补伤害
public final class MeleeCombatHandler {

    private MeleeCombatHandler() {
    }

    public static float onLivingHurt(LivingEntity victim, DamageSource source, float amount) {
        float result = amount;
        if (!(source.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return result;
        }
        // 关键守卫：只处理玩家亲手挥出去的那一下。直接来源是玩家本人还不够——
        // 铁魔法不少法术、新生魔艺的全部伤害、荆棘反伤，直接来源也是他本人，得再看伤害类型
        if (!DamageAttribution.isMeleeSwing(player, source)) {
            return result;
        }

        if (amount <= 0.0F) {
            return result;
        }

        LivingEntity target = victim;
        if (target == player || !target.isAlive()) {
            return result;
        }
        // 横扫余伤和模组的溅射伤害不算一次挥砍：不然一刀扫到五个怪，
        // 专精倍率就乘了五遍、经验也发了五份（见 MeleeSwingTracker）
        if (DamageAttribution.isSplashHit(player, source, target)) {
            return result;
        }
        // 关掉「打玩家给经验」只是不给经验，伤害加成和特化照常生效，和枪械那边一致
        boolean giveXp = !(target instanceof Player) || MasteryConfig.COMMON.xpFromPlayerDamage.get();

        ItemStack stack = MeleeAttackStack.of(player, source);
        ResolvedWeapon weapon = WeaponResolver.resolve(stack);
        if (weapon == null) {
            return result;
        }
        // 拔刀剑的伤害由 SlashBladeCombatHandler 在 DoSlashEvent 里处理；普通左键攻击有可能走到这里，不排除掉就会双倍加成
        if (WeaponKeys.PROVIDER_SLASHBLADE.equals(weapon.providerId())) {
            return result;
        }
        // 只认近战来源而不是排除这几个来源：以后新增的远程来源默认就不会漏进来。
        // 拿法术书、法杖抡人不是施法，弓弩枪托砸人也不是射击，这些武器的专精和特化不该算在这一下上
        if (!WeaponKeys.isMeleeProvider(weapon.providerId())) {
            return result;
        }
        if (!DamageVerdict.handledBy(weapon.providerId(), source, target, player)) {
            return result;
        }

        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return result;
        }

        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();

        // 先按加成生效前的伤害发经验，避免加成 -> 经验 -> 更多加成的正反馈
        double perDamage = MasteryConfig.COMMON.xpPerDamage.get();
        if (giveXp && perDamage > 0.0D) {
            double raw = Math.min(amount * perDamage, MasteryConfig.COMMON.maxXpPerHit.get());
            MasteryHelper.awardXp(data, weapon, Math.max(1L, Math.round(raw)), snapshot);
        }

        MasteryHelper.Bonus bonus = MasteryHelper.computeBonus(data, weapon, snapshot);
        SpecializationValues spec = SpecializationEffects.forData(data, weapon, snapshot);

        // 特化的伤害倍率独立于专精加成再乘一层；条件类的倍率统一由 conditionalMultiplier 算，几个来源共用一份逻辑，不会这边支持那边漏
        double multiplier = bonus.multiplier() * spec.damage()
                * SpecializationEffects.conditionalMultiplier(spec, player, target, null)
                * SpecializationEffects.critMultiplier(spec, player.getRandom())
                * ComboTracker.hit(player, target, spec);
        if (Math.abs(multiplier - 1.0D) > 1.0E-6D) {
            result = (float) (amount * multiplier);
        }
        // 击退在伤害之后才结算，先把倍率登记上
        SpecKnockback.mark(target, player.getUUID(), spec.knockback());
        return result;
    }
}
