package com.flameforge.albionmastery.entry.forge;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.entry.AmEntry;
import com.flameforge.albionmastery.platform.forge.MasteryCapability;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.platform.forge.ForgePlatformAttributes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Forge 总线上的订阅，一个事件一个优先级只订一次，转调 {@link AmEntry}。
 * 优先级和拆分前各处理器上的一致：受伤事件 HIGH 是攻击方加伤，LOW 是受击方特化。
 */
@Mod.EventBusSubscriber(modid = AmMod.MOD_ID)
public final class ForgeEvents {

    private static final ResourceLocation CAP_ID = new ResourceLocation(AmMod.MOD_ID, "mastery");

    private ForgeEvents() {
    }

    @SubscribeEvent
    public static void onLootTableLoad(net.minecraftforge.event.LootTableLoadEvent event) {
        for (var tome : com.flameforge.albionmastery.item.AmItems.tomePools(event.getName())) {
            // Forge 按名字给战利品池去重，不起名的池第二个就加不进去
            event.getTable().addPool(tome.pool().name(AmMod.MOD_ID + "_tome_" + tome.tier().id()).build());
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
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            AmEntry.onServerTickEnd(event.getServer());
        }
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
    public static void onPlayerClone(PlayerEvent.Clone event) {
        Player original = event.getOriginal();
        // 旧实体的 Capability 在死亡时已失效，先 revive 才读得到，读完再失效掉
        original.reviveCaps();
        AmEntry.onPlayerCopy(original, event.getEntity());
        original.invalidateCaps();
    }

    @SubscribeEvent
    public static void onAttachCapabilities(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            event.addCapability(CAP_ID, new MasteryCapability.Provider());
        }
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

    @Mod.EventBusSubscriber(modid = AmMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {

        private ModBus() {
        }

        @SubscribeEvent
        public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
            event.register(MasteryData.class);
        }

        @SubscribeEvent
        public static void onAttributeModification(EntityAttributeModificationEvent event) {
            ForgePlatformAttributes.onAttributeModification(event);
        }
    }
}
