package com.flameforge.albionmastery.compat.superbwarfare.forge;

import com.atsuishio.superbwarfare.api.event.ShootEvent;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareCombat;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfarePlatform;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareShots;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Superb Warfare 在 Forge 上的事件入口，只拆参数、转调 shared 里的逻辑。签名里有它的事件类，
 * 没装时不能让事件总线去反射这个类，所以由登记处判过闸门再注册。
 */
public final class SuperbWarfareForge implements SuperbWarfarePlatform {

    @Override
    public void registerEvents() {
        MinecraftForge.EVENT_BUS.register(SuperbWarfareForge.class);
    }

    @SubscribeEvent
    public static void onShootPre(ShootEvent.Pre event) {
        SuperbWarfareShots.onShootPre(event.getShooter(), event.getData());
    }

    @SubscribeEvent
    public static void onShootPost(ShootEvent.Post event) {
        SuperbWarfareShots.onShootPost(event.getShooter(), event.getData());
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() && !event.getLevel().isClientSide()) {
            SuperbWarfareShots.onEntityJoin(event.getEntity());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingHurt(LivingHurtEvent event) {
        float amount = event.getAmount();
        float result = SuperbWarfareCombat.onHurt(event.getEntity(), event.getSource(), amount);
        if (Float.compare(result, amount) != 0) {
            event.setAmount(result);
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!event.getEntity().level().isClientSide()) {
            SuperbWarfareCombat.onDeath(event.getEntity(), event.getSource());
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        SuperbWarfareShots.clear();
        SuperbWarfareCombat.clear();
    }
}
