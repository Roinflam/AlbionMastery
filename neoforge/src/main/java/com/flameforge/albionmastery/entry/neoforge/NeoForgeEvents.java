package com.flameforge.albionmastery.entry.neoforge;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.entry.AmEntry;
import com.flameforge.albionmastery.event.damage.LivingDamageEvent;
import com.flameforge.albionmastery.event.damage.LivingHurtEvent;
import com.flameforge.albionmastery.platform.neoforge.NeoForgePlatformAttributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * NeoForge 总线上的订阅，一个事件一个优先级只订一次，转调 {@link AmEntry}。
 * 优先级和拆分前各处理器上的一致：本模组的受伤事件 HIGH 是攻击方加伤，LOW 是受击方特化。
 *
 * <p>受伤 / 扣血两个事件是本模组自己的（DamageStages 的 Mixin 发出），第三方来源的处理器也订它们，
 * 那些处理器在模组构造时登记，排在这里前面，和拆分前的先后一样。
 */
@EventBusSubscriber(modid = AmMod.MOD_ID)
public final class NeoForgeEvents {

    private NeoForgeEvents() {
    }

    @SubscribeEvent
    public static void onLootTableLoad(net.neoforged.neoforge.event.LootTableLoadEvent event) {
        var pool = com.flameforge.albionmastery.item.AmItems.tomePool(event.getName());
        if (pool != null) {
            event.getTable().addPool(pool.build());
        }
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        AmEntry.onPlayerAttack(event.getEntity(), event.getTarget());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingHurtHigh(LivingHurtEvent event) {
        float amount = event.getAmount();
        float result = AmEntry.onHurtDealt(event.getEntity(), event.getSource(), amount);
        if (Float.compare(result, amount) != 0) {
            event.setAmount(result);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLivingHurtLow(LivingHurtEvent event) {
        float amount = event.getAmount();
        float result = AmEntry.onHurtTaken(event.getEntity(), event.getSource(), amount);
        if (Float.compare(result, amount) != 0) {
            event.setAmount(result);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent event) {
        AmEntry.onDamageFinal(event.getEntity(), event.getSource(), event.getAmount());
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onKnockBack(LivingKnockBackEvent event) {
        float strength = event.getStrength();
        float result = AmEntry.onKnockback(event.getEntity(), strength);
        if (Float.compare(result, strength) != 0) {
            event.setStrength(result);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingDeathHigh(LivingDeathEvent event) {
        if (!AmEntry.onAllowDeath(event.getEntity(), event.getSource())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLivingDeath(LivingDeathEvent event) {
        AmEntry.onDeath(event.getEntity(), event.getSource());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDeathLowest(LivingDeathEvent event) {
        AmEntry.onDeathFinal(event.getEntity(), event.getSource());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onExperienceDrop(LivingExperienceDropEvent event) {
        AmEntry.onXpDrop(event.getEntity(), event.getAttackingPlayer(), event.getOriginalExperience(),
                event.getDroppedExperience());
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        AmEntry.onEntityJoin(event.getEntity(), event.getLevel(), event.loadedFromDisk());
    }

    @SubscribeEvent
    public static void onArrowLoose(ArrowLooseEvent event) {
        AmEntry.onArrowLoose(event.getEntity(), event.getBow());
    }

    @SubscribeEvent
    public static void onUseItemStart(LivingEntityUseItemEvent.Start event) {
        AmEntry.onUseItemStart(event.getEntity(), event.getItem());
    }

    @SubscribeEvent
    public static void onUseItemStop(LivingEntityUseItemEvent.Stop event) {
        AmEntry.onUseItemStop(event.getEntity(), event.getItem());
    }

    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        AmEntry.onEquipmentChange(event.getEntity(), event.getSlot());
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        AmEntry.onServerTickEnd(event.getServer());
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        AmEntry.onPlayerLogin(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        AmEntry.onPlayerLogout(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        AmEntry.onPlayerRespawn(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        AmEntry.onPlayerChangedDimension(event.getEntity());
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        AmEntry.onRegisterCommands(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        AmEntry.onDatapackSync(event.getPlayer());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        AmEntry.onServerStopping();
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        AmEntry.onServerStopped();
    }

    /** 总线按事件类型自动选，MOD 总线的事件放这个类里只是为了好找。 */
    @EventBusSubscriber(modid = AmMod.MOD_ID)
    public static final class ModBus {

        private ModBus() {
        }

        @SubscribeEvent
        public static void onAttributeModification(EntityAttributeModificationEvent event) {
            NeoForgePlatformAttributes.onAttributeModification(event);
        }
    }
}
