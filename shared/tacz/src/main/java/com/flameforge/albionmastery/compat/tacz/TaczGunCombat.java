package com.flameforge.albionmastery.compat.tacz;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.event.KillRewardHandler;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.ComboTracker;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.compat.TaczSupport;
import com.flameforge.albionmastery.weapon.source.DamageVerdict;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.util.AttachmentDataUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * TACZ 枪械的战斗逻辑，只收原版类型和基本类型。
 *
 * <p>TACZ 的命中、击杀事件两个平台不是同一套类（Forge 版继承 Forge 的 {@code Event}，
 * TaCZ: Refabricated 是自己的回调），订阅、判逻辑端、写回事件由各平台的薄入口做，这里只算数。
 * 调到这里的一定是服务端。
 *
 * <p>击杀奖励不在这里发，统一由 {@link KillRewardHandler} 按生物实际掉落的经验值处理。
 */
public final class TaczGunCombat {

    /** 弹匣剩多少以下算「最后几发」。 */
    private static final double LAST_ROUND_SHARE = 0.3D;

    private TaczGunCombat() {
    }

    /**
     * 枪械命中前：按专精等级放大基础伤害，并按加成生效前的伤害发放经验。
     *
     * @param attacker   开枪的
     * @param hurt       被命中的实体（可能是多部件实体的一个部件）
     * @param gunId      枪械 ID
     * @param baseAmount 加成前的基础伤害
     * @param headshot   是否爆头
     * @return 要写回的基础伤害；不用改时返回 null
     */
    @Nullable
    public static Float onGunHit(@Nullable LivingEntity attacker, @Nullable Entity hurt,
                                 @Nullable ResourceLocation gunId, float baseAmount, boolean headshot) {
        if (!(attacker instanceof ServerPlayer player) || player.isSpectator()) {
            return null;
        }
        if (gunId == null || gunId.getPath().isEmpty()) {
            return null;
        }
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return null;
        }

        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        ResolvedWeapon weapon = ResolvedWeapon.of(
                WeaponKeys.PROVIDER_TACZ_GUN, gunId, TaczSupport.gunType(gunId));

        // 末影龙这类多部件的实体，打中的是某个部件，算到本体头上：不然看目标的倍率、远近、连击全都跳过
        if (hurt != null) {
            hurt = Platform.get().partParent(hurt);
        }
        // 先按「加成生效前」的基础伤害发经验，避免加成 -> 经验 -> 更多加成的正反馈
        awardXpForHit(player, data, weapon, hurt, baseAmount, snapshot);

        if (baseAmount <= 0.0F) {
            return null;
        }
        MasteryHelper.Bonus bonus = MasteryHelper.computeBonus(data, weapon, snapshot);
        // 特化的伤害倍率是乘在专精加成之外的独立一层：
        // 专精加成是「练出来的」，特化是「换来的」，两者相乘而不是相加，
        // 否则重型弹药那 3 倍会被高等级玩家的专精加成稀释成聊胜于无
        SpecializationValues spec = SpecializationEffects.forData(data, weapon, snapshot);
        LivingEntity target = hurt instanceof LivingEntity living ? living : null;
        double multiplier = bonus.multiplier() * spec.damage()
                * SpecializationEffects.conditionalMultiplier(spec, player, target, headshot)
                // 暴击是独立掷的一层；连击按「连续打中同一个目标」叠层，霰弹每颗弹丸各算一次命中
                * SpecializationEffects.critMultiplier(spec, player.getRandom());
        if (target != null) {
            multiplier *= ComboTracker.hit(player, target, spec);
        }
        multiplier *= lastRoundMultiplier(player, gunId, spec);
        if (Math.abs(multiplier - 1.0D) <= 1.0E-6D) {
            return null;
        }
        return (float) (baseAmount * multiplier);
    }

    /**
     * 爆炸弹的溅射伤害按专精和特化缩放，挂在受伤数值的攻击方那一层。
     *
     * <p>TACZ 的「命中前」事件只对直接命中的那一个目标触发；RPG、榴弹的爆炸溅射是直接调受伤（爆炸类伤害，
     * 直接来源是那颗弹），绕过了那个事件，以前溅射一点专精加成、特化倍率都吃不到。
     * 直接命中和溅射是两次独立的伤害，各乘各的，不会重复。打到自己的不管。
     */
    public static float onExplosionHurt(LivingEntity target, DamageSource source, float amount) {
        if (!source.is(DamageTypeTags.IS_EXPLOSION) || amount <= 0.0F) {
            return amount;
        }
        ResolvedWeapon weapon = TaczSupport.fromBullet(source.getDirectEntity());
        if (weapon == null || !(source.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return amount;
        }
        if (target == player || !target.isAlive()) {
            return amount;
        }
        if (!DamageVerdict.handledBy(WeaponKeys.PROVIDER_TACZ_GUN, source, target, player)) {
            return amount;
        }
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return amount;
        }
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        MasteryHelper.Bonus bonus = MasteryHelper.computeBonus(data, weapon, snapshot);
        SpecializationValues spec = SpecializationEffects.forData(data, weapon, snapshot);
        double multiplier = bonus.multiplier() * spec.damage()
                * SpecializationEffects.conditionalMultiplier(spec, player, target, null)
                * SpecializationEffects.critMultiplier(spec, player.getRandom());
        if (Math.abs(multiplier - 1.0D) <= 1.0E-6D) {
            return amount;
        }
        return (float) (amount * multiplier);
    }

    /**
     * 击杀补弹：用枪打死目标后，立刻往弹匣里补回一部分子弹。
     *
     * <p>补的是<b>弹匣里的数</b>（物品 NBT 上的当前弹药），不动背包弹药，
     * 所以对玩家来说等于「白送了几发」。「直接从背包取弹」模式的枪没有弹匣概念，跳过。
     * 容量上限按配件和特化（扩容弹匣）算过之后的值，和换弹逻辑里用的同一套。
     */
    public static void onGunKill(@Nullable LivingEntity attacker, @Nullable Entity killed,
                                 @Nullable ResourceLocation gunId) {
        if (!(attacker instanceof ServerPlayer player) || player.isSpectator() || gunId == null) {
            return;
        }
        ItemStack gun = findHeldGun(player, gunId);
        if (gun == null) {
            return;
        }
        IGun iGun = IGun.getIGunOrNull(gun);
        if (iGun == null || TaczSupport.usesInventoryAmmo(gun)) {
            return;
        }
        SpecializationValues values = SpecializationEffects.forStack(player, gun);
        if (values.killRefill() <= 0.0D) {
            return;
        }

        int capacity = magazineCapacity(gun, gunId, values);
        if (capacity <= 0) {
            return;
        }
        int current = iGun.getCurrentAmmoCount(gun);
        if (current >= capacity) {
            return;
        }
        // 杀玩家按特化写的比例补，杀怪打折；至少补 1 发：
        // 小弹匣手枪按比例算出来 0.4 发，四舍五入成 0 会让这个特化在手枪上完全没感觉
        double ratio = values.killRefill();
        if (!(killed instanceof Player)) {
            ratio *= MasteryConfig.COMMON.killRefillMobRatio.get();
        }
        if (ratio <= 0.0D) {
            return;
        }
        int refill = Math.max(1, (int) Math.round(capacity * ratio));
        iGun.setCurrentAmmoCount(gun, Math.min(capacity, current + refill));
    }

    private static void awardXpForHit(ServerPlayer player, MasteryData data, ResolvedWeapon weapon,
                                      @Nullable Entity hurtEntity, float baseAmount,
                                      MasteryConfig.Snapshot snapshot) {
        if (baseAmount <= 0.0F) {
            return;
        }
        // 只有打到活体才给经验，打靶子 / 载具不给，防止刷经验
        if (!(hurtEntity instanceof LivingEntity living) || !living.isAlive() || living == player) {
            return;
        }
        // TACZ 先发命中事件、再结算伤害，不管伤害最后有没有生效：盔甲架、无敌的目标、
        // 创造模式或关了 PVP 的玩家都会走到这里，照发经验就能对着打不死的东西刷
        if (living instanceof ArmorStand || living.isInvulnerable()) {
            return;
        }
        if (living instanceof Player target && (target.getAbilities().invulnerable
                || !player.server.isPvpAllowed() || !MasteryConfig.COMMON.xpFromPlayerDamage.get())) {
            return;
        }
        double perDamage = MasteryConfig.COMMON.xpPerDamage.get();
        if (perDamage <= 0.0D) {
            return;
        }
        // 命中经验受单次上限约束，防止被超高伤害的自定义枪包刷爆
        double raw = Math.min(baseAmount * perDamage, MasteryConfig.COMMON.maxXpPerHit.get());
        MasteryHelper.awardXp(data, weapon, Math.max(1L, Math.round(raw)), snapshot);
    }

    /**
     * 残弹加成：这一枪打出去之后弹匣只剩最后三成（含）以下，就乘特化给的倍率。
     * 命中时弹匣里已经扣掉这一发了，所以一个 30 发的弹匣从第 22 发开始吃加成。背包直读的枪没有弹匣，不算。
     */
    private static double lastRoundMultiplier(ServerPlayer player, ResourceLocation gunId, SpecializationValues spec) {
        if (spec.lastRoundDamage() == 1.0D) {
            return 1.0D;
        }
        ItemStack gun = findHeldGun(player, gunId);
        IGun iGun = gun == null ? null : IGun.getIGunOrNull(gun);
        if (iGun == null || TaczSupport.usesInventoryAmmo(gun)) {
            return 1.0D;
        }
        int capacity = magazineCapacity(gun, gunId, spec);
        if (capacity <= 0) {
            return 1.0D;
        }
        return iGun.getCurrentAmmoCount(gun) <= Math.ceil(capacity * LAST_ROUND_SHARE)
                ? spec.lastRoundDamage() : 1.0D;
    }

    /** 配件加成之后、再乘特化的弹匣倍率，和换弹逻辑里用的同一套；查不到枪械数据时返回 0。 */
    private static int magazineCapacity(ItemStack gun, ResourceLocation gunId, SpecializationValues values) {
        Optional<CommonGunIndex> index = TimelessAPI.getCommonGunIndex(gunId);
        if (index.isEmpty()) {
            return 0;
        }
        GunData gunData = index.get().getGunData();
        int capacity = AttachmentDataUtils.getAmmoCountWithAttachment(gun, gunData);
        if (values.magazine() != 1.0D) {
            capacity = Math.max(1, (int) Math.round(capacity * values.magazine()));
        }
        return capacity;
    }

    /** 击杀事件只给枪械 ID 不给物品堆，补弹要改物品 NBT，只能自己按 ID 去手里对。 */
    @Nullable
    private static ItemStack findHeldGun(ServerPlayer player, ResourceLocation gunId) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            IGun iGun = IGun.getIGunOrNull(stack);
            if (iGun != null && gunId.equals(iGun.getGunId(stack))) {
                return stack;
            }
        }
        return null;
    }
}
