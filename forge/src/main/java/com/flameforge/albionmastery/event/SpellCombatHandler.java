package com.flameforge.albionmastery.event;

import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.DamageVerdict;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.ComboTracker;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.compat.IronsSpellsSupport;
import io.redspace.ironsspellbooks.api.events.ModifySpellLevelEvent;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraftforge.event.TickEvent;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import javax.annotation.Nullable;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import net.minecraftforge.event.server.ServerStoppedEvent;
import java.util.ArrayList;
import java.util.List;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import com.flameforge.albionmastery.weapon.compat.AddonSpellDamage;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import com.flameforge.albionmastery.mastery.spec.SpecMoveSpeed;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;

// 本体法术的基础倍率（专精加成 × 特化强度）乘在法术强度上（AbstractSpellPowerMixin），受伤事件这里只管必须知道目标才能算的条件倍率、暴击、连击；附属法术的基础倍率不进强度（强度会放大它们的范围和召唤数量），在受伤事件里乘到伤害上
// 专精加成按配置比例折一份到冷却和法力上（IronsSpellsSupport.masteryReductionFactor），传送、净化这类没有数值的法术靠它体现等级；经验不在这里发，统一在 MasteryExperienceHook
// 效果时长：本体多是「法术强度 × 20 tick」，强度涨了时长自然涨；少数写死的列在 spellEffectDurationSpells，效果加到身上时（MobEffectEvent.Added）按专精倍率延长，两条路互不重叠
// 冷却 3.15 起由 SpellCooldownHandler 接冷却事件调 cooldownFor，更早的版本由 LegacySpellCooldownMixin 调；法术等级走 ModifySpellLevelEvent，运行快照里恒为 0，实际不再加等级；这几个事件客户端也触发，取数据走 forWeapon、两端各读各的；签名里有铁魔法的事件类，没装时不能碰，由主类判断装了才手动注册
public final class SpellCombatHandler {

    private SpellCombatHandler() {
    }

    // 挂在通用受伤事件上、按伤害源是不是铁魔法的法术伤害来认，不用铁魔法自己的法术伤害事件：地震、火山爆发、召唤物是直接造成伤害的，不发那个事件；那个事件又发在友伤判定之前，被挡掉的伤害也会叠连击、掷暴击
    // 附属用自己伤害类型打的伤害没有法术信息，交给 AddonSpellDamage 去认
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSpellHurt(LivingHurtEvent event) {
        float amount = event.getAmount();
        if (amount <= 0.0F) {
            return;
        }
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        LivingEntity target = event.getEntity();
        if (target == player || !target.isAlive()) {
            return;
        }
        if (!DamageVerdict.handledBy(WeaponKeys.PROVIDER_IRONS_SPELLS, source, target, player)) {
            return;
        }
        AbstractSpell spell = source instanceof SpellDamageSource spellSource
                ? spellSource.spell()
                : AddonSpellDamage.find(player, source);
        ResolvedWeapon weapon = IronsSpellsSupport.ofSpell(spell);
        if (weapon == null) {
            return;
        }
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return;
        }
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        SpecializationValues spec = SpecializationEffects.forData(data, weapon, snapshot);

        // 本体法术的基础倍率已在 AbstractSpellPowerMixin 里乘进法术强度，这里再乘就是双倍，只乘看目标才知道的条件倍率、暴击、连击
        // 附属法术的倍率不进强度（强度会放大它们的范围和召唤数量），基础倍率在这里乘到伤害上
        double multiplier = SpecializationEffects.conditionalMultiplier(spec, player, target, null)
                * SpecializationEffects.critMultiplier(spec, player.getRandom())
                * ComboTracker.hit(player, target, spec);
        if (!IronsSpellsSupport.scalesSpellPower(spell)) {
            multiplier *= IronsSpellsSupport.powerMultiplier(player, spell);
        }
        if (Math.abs(multiplier - 1.0D) > 1.0E-6D) {
            event.setAmount((float) (amount * multiplier));
        }
    }

    // 不在 SpellOnCastEvent 里做：它在吟唱完、法术真正放出去时才触发，而施法动作一开始吟唱就播了，那时再写属性永远慢一整次施法
    // 这个事件在铁魔法发「开始吟唱」的包之前触发，赶得上
    @SubscribeEvent
    public static void onSpellPreCast(SpellPreCastEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer caster)) {
            return;
        }
        ResourceLocation spellId = ResourceLocation.tryParse(event.getSpellId());
        AbstractSpell spell = spellId == null ? null : SpellRegistry.getSpell(spellId);
        // 只有长吟唱才有前摇动作；瞬发和持续引导的施法时间不改
        if (spell == null || spell.getCastType() != CastType.LONG) {
            SpecMoveSpeed.refreshCastSpeed(caster, 1.0D);
            return;
        }
        SpecializationValues spec = SpecializationEffects.forWeapon(caster, IronsSpellsSupport.ofSpell(spell));
        double castTime = spec.castTime();
        // 补放那一次的引导时间被 SpellCastTimeMixin 额外乘了一道系数（默认减半），
        // 动画不跟着乘的话，动作才抬到一半法术就放出去了，看着像被打断
        if (isEchoCasting(caster)) {
            castTime *= MasteryConfig.COMMON.doubleCastTimeFactor.get();
        }
        SpecMoveSpeed.refreshCastSpeed(caster, castTime);
    }

    @SubscribeEvent
    public static void onSpellCast(SpellOnCastEvent event) {
        if (event.isCanceled() || event.getEntity() == null) {
            return;
        }
        ResourceLocation spellId = ResourceLocation.tryParse(event.getSpellId());
        if (spellId == null) {
            return;
        }
        AbstractSpell spell = SpellRegistry.getSpell(spellId);
        if (event.getEntity() instanceof ServerPlayer caster) {
            AddonSpellDamage.recordCast(caster, spell);
        }
        ResolvedWeapon weapon = IronsSpellsSupport.ofSpell(spell);
        SpecializationValues spec = SpecializationEffects.forWeapon(event.getEntity(), weapon);
        if (MasteryConfig.COMMON.debugLogging.get()) {
            com.flameforge.albionmastery.AmMod.LOGGER.info(
                    "[albionmastery] 施法事件: {} 来源 {} 端 {} 法力倍率 {} 双重施法 {}",
                    spellId, event.getCastSource(), event.getEntity().level().isClientSide() ? "客户端" : "服务端",
                    spec.manaCost(), spec.doubleCast());
        }
        double factor = spec.manaCost() * IronsSpellsSupport.masteryReductionFactor(
                event.getEntity(), weapon,
                SpecializationEffects.snapshotFor(event.getEntity()).spellMasteryManaShare);
        if (factor != 1.0D && event.getManaCost() > 0) {
            // 至少留 1 点，别把付费法术变成免费的
            event.setManaCost(Math.max(1, (int) Math.round(event.getManaCost() * factor)));
        }
        queueDoubleCast(event, spell, spec);
    }

    private static final java.util.Queue<PendingCast> PENDING_CASTS = new java.util.concurrent.ConcurrentLinkedQueue<>();

    private static final java.util.Map<UUID, EchoRecord> ECHO_COOLDOWN_SKIP = new java.util.concurrent.ConcurrentHashMap<>();

    // 吟唱最长的法术也能在这之内放完
    private static final long ECHO_COOLDOWN_WINDOW = 400L;

    private record EchoRecord(AbstractSpell spell, long expiresAt) {
    }

    private static final int ECHO_RETRY_TICKS = 5;
    private static final int ECHO_MAX_RETRIES = 8;

    // 服务端关掉时清空：单人世界退出再进一个游戏时间更早的存档，旧队首永远不到期，后面的补放全被卡住，还攥着上一个世界的玩家
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PENDING_CASTS.clear();
        ECHO_COOLDOWN_SKIP.clear();
        AddonSpellDamage.clear();
    }

    // 补放走和玩家按键一样的完整流程（attemptInitiateCast），用 CastSource.COMMAND：铁魔法对这个来源不扣法力、不算冷却；补放本身也触发施法事件，靠来源是 COMMAND 认出来跳过，不会套娃
    // 不在事件里直接放，排到下一 tick：事件触发时铁魔法还在这次施放的中间，立刻再放会打架
    private static void queueDoubleCast(SpellOnCastEvent event, @Nullable AbstractSpell spell,
                                        SpecializationValues spec) {
        if (spell == null || spec.doubleCast() <= 0.0D || event.getCastSource() == CastSource.COMMAND) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!canDoubleCast(spell)) {
            return;
        }
        // 可重复施放的法术（雷霆步、传送门、邪能冲击之类）补放会被当成「再放一次」，
        // 直接消耗掉玩家的一次重复施放机会（比如 0.2 秒后自动传回去），不补
        if (spell.getRecastCount(event.getSpellLevel(), player) > 0) {
            return;
        }
        if (player.getRandom().nextDouble() >= spec.doubleCast()) {
            return;
        }
        // 记下这次是从哪个装备槽放的（书 / 主手 / 副手），补放时沿用，铁魔法靠它找施法物品
        String slot = IronsSpellsSupport.castingSlot(player);
        PENDING_CASTS.add(new PendingCast(player, spell, event.getSpellLevel(), slot,
                player.level().getGameTime() + DOUBLE_CAST_DELAY_TICKS, 0));
        if (MasteryConfig.COMMON.debugLogging.get()) {
            com.flameforge.albionmastery.AmMod.LOGGER.info("[albionmastery] 双重施法排队: {} 玩家 {} 概率 {}",
                    spell.getSpellResource(), player.getGameProfile().getName(), spec.doubleCast());
        }
    }

    // 0.2 秒，让两发看得出是两发
    private static final int DOUBLE_CAST_DELAY_TICKS = 4;

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING_CASTS.isEmpty() || event.getServer() == null) {
            return;
        }
        long now = event.getServer().overworld().getGameTime();
        List<PendingCast> deferred = new ArrayList<>();
        while (!PENDING_CASTS.isEmpty() && PENDING_CASTS.peek().dueTick() <= now) {
            PendingCast pending = PENDING_CASTS.poll();
            ServerPlayer player = pending.player();
            if (player.isRemoved() || !player.isAlive()) {
                continue;
            }
            // 玩家已经在读下一个法术了：attemptInitiateCast 发现正在施法会直接取消当前的施法，
            // 补放反而把玩家自己的法术打断，补放本身也放不出来。晚几 tick 再试，等太久就算了
            if (MagicData.getPlayerMagicData(player).isCasting()) {
                if (pending.attempts() < ECHO_MAX_RETRIES) {
                    deferred.add(new PendingCast(player, pending.spell(), pending.level(), pending.slot(),
                            now + ECHO_RETRY_TICKS, pending.attempts() + 1));
                }
                continue;
            }
            ItemStack castingItem = IronsSpellsSupport.equippedSpellbook(player);
            if (castingItem.isEmpty()) {
                castingItem = player.getMainHandItem();
            }
            // 标记「这次是补放」：SpellCastTimeMixin 看到标记就把引导时间乘系数；
            // attemptInitiateCast 里算引导时间是同步的，调完立刻摘标记
            ECHO_CASTING.add(player.getUUID());
            try {
                boolean started = pending.spell().attemptInitiateCast(castingItem, pending.level(),
                        player.level(), player, CastSource.COMMAND, false, pending.slot());
                if (started) {
                    // 补放结束时铁魔法会照常挂一次冷却（它不看「不触发冷却」那个参数），
                    // 冷却条就在补放后又从头走一遍。记下来，冷却事件里认出这一次就取消
                    ECHO_COOLDOWN_SKIP.put(player.getUUID(), new EchoRecord(pending.spell(), now + ECHO_COOLDOWN_WINDOW));
                }
                if (MasteryConfig.COMMON.debugLogging.get()) {
                    com.flameforge.albionmastery.AmMod.LOGGER.info(
                            "[albionmastery] 双重施法补放: {} 玩家 {} 结果 {}",
                            pending.spell().getSpellResource(), player.getGameProfile().getName(), started);
                }
            } catch (Exception exception) {
                com.flameforge.albionmastery.AmMod.LOGGER.warn("双重施法补放失败: {}",
                        pending.spell().getSpellResource(), exception);
            } finally {
                ECHO_CASTING.remove(player.getUUID());
            }
        }
        PENDING_CASTS.addAll(deferred);
    }

    private record PendingCast(ServerPlayer player, AbstractSpell spell, int level, String slot, long dueTick,
                               int attempts) {
    }

    private static final Set<UUID> ECHO_CASTING = new HashSet<>();

    public static boolean isEchoCasting(net.minecraft.world.entity.player.Player player) {
        return ECHO_CASTING.contains(player.getUUID());
    }

    // 持续引导类不补：补放会让玩家平白进入一段引导
    // 召唤类不补：召唤物翻倍强度差一个量级，很多召唤法术有数量上限、补放会把前一批替掉；按类名认（带 Summon），类名里没有的在配置里点名
    private static boolean canDoubleCast(AbstractSpell spell) {
        if (spell.getCastType() == CastType.CONTINUOUS) {
            return false;
        }
        if (spell.getClass().getSimpleName().contains("Summon")) {
            return false;
        }
        ResourceLocation id = spell.getSpellResource();
        return id == null || !MasteryConfig.COMMON.doubleCastExcludedSpells.get().contains(id.toString());
    }

    public static boolean consumeEchoCooldown(net.minecraft.world.entity.player.Player entity, AbstractSpell spell,
                                              CastSource source) {
        if (source != CastSource.COMMAND || entity.level().isClientSide()) {
            return false;
        }
        EchoRecord echo = ECHO_COOLDOWN_SKIP.get(entity.getUUID());
        if (echo != null && echo.spell() == spell && entity.level().getGameTime() <= echo.expiresAt()) {
            ECHO_COOLDOWN_SKIP.remove(entity.getUUID());
            return true;
        }
        return false;
    }

    public static int cooldownFor(net.minecraft.world.entity.player.Player entity, AbstractSpell spell, int cooldown) {
        if (cooldown <= 0) {
            return cooldown;
        }
        ResolvedWeapon weapon = IronsSpellsSupport.ofSpell(spell);
        SpecializationValues spec = SpecializationEffects.forWeapon(entity, weapon);
        double factor = spec.spellCooldown() * IronsSpellsSupport.masteryReductionFactor(
                entity, weapon, SpecializationEffects.snapshotFor(entity).spellMasteryCooldownShare);
        return factor == 1.0D ? cooldown : Math.max(1, (int) Math.round(cooldown * factor));
    }

    @SubscribeEvent
    public static void onModifySpellLevel(ModifySpellLevelEvent event) {
        if (event.getEntity() == null) {
            return;
        }
        ResolvedWeapon weapon = IronsSpellsSupport.ofSpell(event.getSpell());
        SpecializationValues spec = SpecializationEffects.forWeapon(event.getEntity(), weapon);
        int add = (int) Math.round(spec.spellLevel());
        if (add > 0) {
            event.addLevels(add);
        }
    }

    // 效果和法术对号：效果来源实体正在施法就按它，否则被加效果的实体自己正在施法（自己给自己上增益）就按它；两边都不在施法说明是别的东西上的效果，不动
    // 延长用 MobEffectInstance.update：只在新时长更长时覆盖，等级不变，和原版效果刷新走同一条路，不会弄乱隐藏效果之类的字段
    @SubscribeEvent
    public static void onEffectAdded(MobEffectEvent.Added event) {
        LivingEntity target = event.getEntity();
        if (target == null || target.level().isClientSide()) {
            return;
        }
        MobEffectInstance instance = event.getEffectInstance();
        if (instance == null || instance.getDuration() <= 0 || instance.isInfiniteDuration()) {
            return;
        }
        ServerPlayer caster = null;
        AbstractSpell spell = null;
        Entity source = event.getEffectSource();
        if (source instanceof ServerPlayer sourcePlayer) {
            spell = IronsSpellsSupport.castingSpell(sourcePlayer);
            caster = spell == null ? null : sourcePlayer;
        }
        if (spell == null && target instanceof ServerPlayer self) {
            spell = IronsSpellsSupport.castingSpell(self);
            caster = spell == null ? null : self;
        }
        if (spell == null || caster == null || caster.isSpectator()) {
            return;
        }
        ResourceLocation spellId = spell.getSpellResource();
        if (spellId == null || !MasteryConfig.COMMON.spellEffectDurationSpells.get().contains(spellId.toString())) {
            return;
        }
        ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(instance.getEffect());
        if (effectId == null || isCastStateEffect(effectId)
                || MasteryConfig.COMMON.spellEffectDurationIgnoredEffects.get().contains(effectId.toString())) {
            return;
        }
        double multiplier = IronsSpellsSupport.powerMultiplier(caster, spell);
        if (multiplier <= 1.0D) {
            return;
        }
        int longer = (int) Math.round(instance.getDuration() * multiplier);
        if (longer > instance.getDuration()) {
            instance.update(new MobEffectInstance(instance.getEffect(), longer, instance.getAmplifier(),
                    instance.isAmbient(), instance.isVisible(), instance.showIcon()));
        }
    }

    // 施法状态类的效果（铁魔法用效果标记「正在吟唱」「正在循环」）时长就是施法时长本身，延长了会让施法卡住，必须跳过
    // 按 ID 认：以 _cast / _loop 结尾，或含 casting / resource
    private static boolean isCastStateEffect(ResourceLocation effectId) {
        String path = effectId.getPath();
        return path.endsWith("_cast") || path.endsWith("_loop")
                || path.contains("casting") || path.contains("resource");
    }
}
