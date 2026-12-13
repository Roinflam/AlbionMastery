package com.flameforge.albionmastery.event;

import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.spec.ComboTracker;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.compat.ArsNouveauSupport;
import com.hollingsworth.arsnouveau.api.event.EffectResolveEvent;
import com.hollingsworth.arsnouveau.api.event.SpellCostCalcEvent;
import com.hollingsworth.arsnouveau.api.event.SpellDamageEvent;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import com.flameforge.albionmastery.mastery.spec.DamageAttribution;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

// 法术数值是「基础 + 增幅数 × 每级」的加法，没有铁魔法那样可以乘倍率的总闸，所以伤害、治疗 / 效果时长、法力分三路接
// 治疗和效果时长靠 EffectResolveEvent.Pre / Post 圈出结算窗口，窗口内的回血和上效果按强度放大；结算同步、单线程，窗口里的事一定是这个效果引起的
public final class ArsCombatHandler {

    private static ServerPlayer resolvingCaster;

    private static double resolvingStrength = 1.0D;

    private ArsCombatHandler() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEffectResolvePre(EffectResolveEvent.Pre event) {
        resolvingCaster = null;
        resolvingStrength = 1.0D;
        if (event.world == null || event.world.isClientSide() || event.isCanceled()) {
            return;
        }
        if (!(event.shooter instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        double strength = ArsNouveauSupport.spellStrength(player, event.spell);
        if (strength > 0.0D && strength != 1.0D) {
            resolvingCaster = player;
            resolvingStrength = strength;
        }
    }

    // 别的模组取消结算事件时魔艺不发 Post，记录会一直留着，之后任何实体的回血、药水效果都会被缩放，所以每 tick 末尾兜底清一次
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        resolvingCaster = null;
        resolvingStrength = 1.0D;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEffectResolvePost(EffectResolveEvent.Post event) {
        resolvingCaster = null;
        resolvingStrength = 1.0D;
    }

    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event) {
        // 单人世界客户端线程也会走到这里，读的却是服务端线程设的静态值；特化自己的回血也不放大
        if (resolvingCaster == null || event.getAmount() <= 0.0F || event.getEntity().level().isClientSide()
                || SpecializationCombatHandler.isSpecHealing()) {
            return;
        }
        event.setAmount((float) (event.getAmount() * resolvingStrength));
    }

    @SubscribeEvent
    public static void onEffectAdded(MobEffectEvent.Added event) {
        if (resolvingCaster == null || resolvingStrength <= 1.0D || event.getEntity().level().isClientSide()) {
            return;
        }
        MobEffectInstance instance = event.getEffectInstance();
        if (instance == null || instance.getDuration() <= 0 || instance.isInfiniteDuration()) {
            return;
        }
        int longer = (int) Math.round(instance.getDuration() * resolvingStrength);
        if (longer > instance.getDuration()) {
            instance.update(new MobEffectInstance(instance.getEffect(), longer, instance.getAmplifier(),
                    instance.isAmbient(), instance.isVisible(), instance.showIcon()));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSpellDamage(SpellDamageEvent.Pre event) {
        if (event.isCanceled() || event.damage <= 0.0F || event.context == null) {
            return;
        }
        if (!(event.caster instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        Spell spell = event.context.getSpell();
        // 吸血、命中特效、击杀回血、嗜战在通用处理里按这里登记的法术认武器
        SpecializationValues spec = ArsNouveauSupport.spellSpec(player, spell);
        DamageAttribution.beginArsDamage(player, ArsNouveauSupport.primaryWeapon(spell), spec);
        // 特化数值上面刚算过，直接传进去复用，别让它在里面再合并一遍全部符文
        double multiplier = ArsNouveauSupport.spellStrength(player, spell, spec);
        LivingEntity target = event.target instanceof LivingEntity living ? living : null;
        if (target != null && target != player) {
            multiplier *= SpecializationEffects.conditionalMultiplier(spec, player, target, null)
                    * ComboTracker.hit(player, target, spec);
        }
        multiplier *= SpecializationEffects.critMultiplier(spec, player.getRandom());
        if (Math.abs(multiplier - 1.0D) > 1.0E-6D) {
            event.damage = (float) (event.damage * multiplier);
        }
    }

    // 吸血不在这里算：按「请求伤害」算会没扣护甲、也不按目标剩余血量封顶，交给 SpecializationCombatHandler 按实际扣掉的血算
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSpellDamagePost(SpellDamageEvent.Post event) {
        DamageAttribution.endArsDamage();
    }

    // 和弓箭同一个做法：投射物在 addFreshEntity 之前已经 shoot 过、穿透也按增幅符文算好了，加入世界时直接改速度和剩余穿透数
    // 区块重新加载进来的旧投射物不再改，否则每加载一次快一截
    @SubscribeEvent
    public static void onProjectileSpawn(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk()
                || !(event.getEntity() instanceof EntityProjectileSpell projectile)) {
            return;
        }
        // 用 resolver() 取结算器：公有字段 spellResolver 已标记待删除，两者是同一个对象
        // 同步数据的默认值是空法术的结算器，不会是 null，算出来是中性值，不改速度、不加穿透
        if (!(projectile.getOwner() instanceof ServerPlayer player)) {
            return;
        }
        SpellResolver resolver = projectile.resolver();
        if (resolver == null) {
            return;
        }
        SpecializationValues spec = ArsNouveauSupport.projectileSpec(player, resolver.spell);
        if (spec.bulletSpeed() != 1.0D) {
            Vec3 motion = projectile.getDeltaMovement();
            projectile.setDeltaMovement(motion.scale(spec.bulletSpeed()));
        }
        int pierce = (int) Math.round(spec.pierce());
        if (pierce > 0) {
            projectile.pierceLeft += pierce;
        }
    }

    // 魔艺判定够不够法力发 SpellCostCalcEvent.Pre、真扣时发 Post，各从原价算起；监听基类，两次按同一倍率折算，不会叠乘
    // 不能只接 Post：判定阶段仍按原价，折扣大时会出现够折后价却放不出
    @SubscribeEvent
    public static void onSpellCost(SpellCostCalcEvent event) {
        if (event.context == null || event.currentCost <= 0) {
            return;
        }
        LivingEntity caster = event.context.getUnwrappedCaster();
        double factor = ArsNouveauSupport.manaFactor(caster, event.context.getSpell());
        if (factor != 1.0D) {
            event.currentCost = Math.max(1, (int) Math.round(event.currentCost * factor));
        }
    }
}
