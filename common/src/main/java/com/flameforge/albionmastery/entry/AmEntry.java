package com.flameforge.albionmastery.entry;

import com.flameforge.albionmastery.event.BowCombatHandler;
import com.flameforge.albionmastery.event.CommonEventHandler;
import com.flameforge.albionmastery.event.KillRewardHandler;
import com.flameforge.albionmastery.event.MeleeCombatHandler;
import com.flameforge.albionmastery.event.SpecializationCombatHandler;
import com.flameforge.albionmastery.mastery.armor.ArmorBonus;
import com.flameforge.albionmastery.mastery.armor.ArmorCombat;
import com.flameforge.albionmastery.weapon.source.DamageVerdict;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 两端和服务端的事件入口。各平台只负责订阅、取参数、转调、把返回值写回事件；
 * 同一个钩子里几个处理器的先后就是这里的调用顺序，平台那边不能另排。
 *
 * <p>只管原版来源和通用逻辑；第三方模组自己的事件由那个来源在平台模块里的处理器直接订阅。
 */
public final class AmEntry {

    private AmEntry() {
    }

    public static void onPlayerAttack(Player player, Entity target) {
        CommonEventHandler.onAttackEntity(player, target);
    }

    /** 减伤前、可改数值，整段：先是攻击方各来源的加伤和命中经验，再是受击方的特化。 */
    public static float onHurt(LivingEntity victim, DamageSource source, float amount) {
        return onHurtTaken(victim, source, onHurtDealt(victim, source, amount));
    }

    /** 攻击方各来源的加伤和命中经验（Forge 上是受伤事件 HIGH 那一层）。 */
    public static float onHurtDealt(LivingEntity victim, DamageSource source, float amount) {
        float result = BowCombatHandler.onArrowHit(victim, source, amount);
        result = MeleeCombatHandler.onLivingHurt(victim, source, result);
        for (HurtModifier modifier : DEALT_MODIFIERS) {
            result = modifier.apply(victim, source, result);
        }
        return ArmorCombat.onHurtDealt(victim, source, result);
    }

    /** 改受伤数值的处理器，返回要写回的伤害。 */
    @FunctionalInterface
    public interface HurtModifier {
        float apply(LivingEntity victim, DamageSource source, float amount);
    }

    private static final List<HurtModifier> DEALT_MODIFIERS = new CopyOnWriteArrayList<>();

    /**
     * shared 里的来源往攻击方那一层追加处理器，排在弓弩、近战之后，按登记先后。
     * 它们的事件类型两个平台不一样，自己订阅不了原版受伤，借这一层两边一起接上。
     */
    public static void addDealtModifier(HurtModifier modifier) {
        DEALT_MODIFIERS.add(modifier);
    }

    /** 受击方的特化（Forge 上是受伤事件 LOW 那一层）。 */
    public static float onHurtTaken(LivingEntity victim, DamageSource source, float amount) {
        return ArmorCombat.onHurtTaken(victim, source, SpecializationCombatHandler.onPlayerHurt(victim, source, amount));
    }

    /** 吸收之后、扣血之前，只读。 */
    public static void onDamageFinal(LivingEntity victim, DamageSource source, float amount) {
        SpecializationCombatHandler.onLivingDamage(victim, source, amount);
        ArmorCombat.onDamageFinal(victim, source, amount);
    }

    public static float onKnockback(LivingEntity victim, float strength) {
        return ArmorCombat.onKnockback(victim, SpecializationCombatHandler.onKnockBack(victim, strength));
    }

    /** 死亡：击杀回血、嗜战。 */
    public static void onDeath(LivingEntity victim, DamageSource source) {
        SpecializationCombatHandler.onLivingDeath(victim, source);
        ArmorCombat.onKill(victim, source);
    }

    /** 受到致命伤害、马上要死的时候问一次；返回 false 时调用方取消这次死亡（血量已由这里改好）。 */
    public static boolean onAllowDeath(LivingEntity victim, DamageSource source) {
        return ArmorCombat.allowDeath(victim, source);
    }

    /** 死亡的最后一层：NPC 的击杀经验。 */
    public static void onDeathFinal(LivingEntity victim, DamageSource source) {
        KillRewardHandler.onNpcDeath(victim, source);
    }

    public static void onXpDrop(LivingEntity victim, @Nullable Player attacker, int originalExperience,
                                int droppedExperience) {
        KillRewardHandler.onExperienceDrop(victim, attacker, originalExperience, droppedExperience);
    }

    /** 实体进世界；{@code loadedFromDisk} 为真的是区块读回来的旧实体。 */
    public static void onEntityJoin(Entity entity, Level level, boolean loadedFromDisk) {
        BowCombatHandler.onArrowSpawn(entity, level, loadedFromDisk);
        for (EntityJoinListener listener : JOIN_LISTENERS) {
            listener.onJoin(entity, level, loadedFromDisk);
        }
    }

    @FunctionalInterface
    public interface EntityJoinListener {
        void onJoin(Entity entity, Level level, boolean loadedFromDisk);
    }

    private static final List<EntityJoinListener> JOIN_LISTENERS = new CopyOnWriteArrayList<>();

    /**
     * shared 里的来源接实体进世界，排在弓弩之后，按登记先后。Fabric API 的 ENTITY_LOAD
     * 分不出区块读回来的实体，平台那边的入口分得出，走这里就能拿到 {@code loadedFromDisk}。
     */
    public static void addEntityJoinListener(EntityJoinListener listener) {
        JOIN_LISTENERS.add(listener);
    }

    public static void onArrowLoose(Player player, ItemStack bow) {
        BowCombatHandler.onArrowLoose(player, bow);
    }

    public static void onUseItemStart(LivingEntity entity, ItemStack item) {
        CommonEventHandler.onUseItemStart(entity, item);
    }

    public static void onUseItemStop(LivingEntity entity, ItemStack item) {
        CommonEventHandler.onUseItemStop(entity, item);
    }

    public static void onEquipmentChange(LivingEntity entity, EquipmentSlot slot) {
        SpecializationCombatHandler.onEquipmentChange(entity, slot);
        ArmorCombat.onEquipmentChange(entity, slot);
    }

    public static void onServerTickEnd(@Nullable MinecraftServer server) {
        BowCombatHandler.onServerTickEnd();
        CommonEventHandler.onServerTickEnd(server);
        CommonEventHandler.onServerTickEndSources();
        SpecializationCombatHandler.onServerTickEnd(server);
        if (server != null) {
            ArmorCombat.onServerTickEnd(server);
        }
    }

    public static void onPlayerLogin(Player player) {
        CommonEventHandler.onPlayerLoggedIn(player);
        if (player instanceof ServerPlayer serverPlayer) {
            ArmorCombat.onLogin(serverPlayer);
        }
    }

    public static void onPlayerLogout(Player player) {
        CommonEventHandler.onPlayerLoggedOut(player);
        SpecializationCombatHandler.onPlayerLoggedOut(player);
        ArmorCombat.forget(player);
    }

    public static void onPlayerRespawn(Player player) {
        CommonEventHandler.onPlayerRespawn(player);
        if (player instanceof ServerPlayer serverPlayer) {
            ArmorCombat.onLogin(serverPlayer);
        }
    }

    public static void onPlayerChangedDimension(Player player) {
        CommonEventHandler.onPlayerChangedDimension(player);
        if (player instanceof ServerPlayer serverPlayer) {
            ArmorBonus.markDirty(serverPlayer);
        }
    }

    /** 死亡或从末地回来时新玩家实体接过旧实体的数据。平台负责让旧实体的数据在这期间读得到。 */
    public static void onPlayerCopy(Player original, Player fresh) {
        CommonEventHandler.onPlayerClone(original, fresh);
    }

    public static void onRegisterCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        CommonEventHandler.onRegisterCommands(dispatcher);
    }

    /** 数据包同步；{@code target} 为 null 表示重载完成后发给全体。 */
    public static void onDatapackSync(@Nullable ServerPlayer target) {
        CommonEventHandler.onDatapackSync(target);
    }

    public static void onServerStopping() {
        SpecializationCombatHandler.onServerStopping();
        ArmorCombat.clear();
        DamageVerdict.clear();
    }

    public static void onServerStopped() {
        CommonEventHandler.onServerStopped();
    }
}
