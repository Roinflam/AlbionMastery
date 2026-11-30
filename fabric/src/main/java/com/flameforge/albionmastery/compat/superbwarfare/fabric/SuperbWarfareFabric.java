package com.flameforge.albionmastery.compat.superbwarfare.fabric;

import com.atsuishio.superbwarfare.api.event.ShootEvent;
import com.atsuishio.superbwarfare.api.event.SuperbWarfareEvents;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareCombat;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfarePlatform;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareShots;
import com.flameforge.albionmastery.entry.AmEntry;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

/**
 * Superb Warfare ReFabricated 1.21.1 的入口。它的 {@code ShootEvent} 不走事件总线，由它自己的
 * {@link SuperbWarfareEvents} 按类分发（{@code GunItem.beforeShoot} / {@code afterShoot}，只在服务端）。
 * 受伤借 {@link AmEntry} 攻击方那一层，位置和 NeoForge 上受伤事件 HIGH 那一层相同。
 */
public final class SuperbWarfareFabric implements SuperbWarfarePlatform {

    @Override
    public void registerEvents() {
        SuperbWarfareEvents.register(ShootEvent.Pre.class,
                event -> SuperbWarfareShots.onShootPre(event.getShooter(), event.getData()));
        SuperbWarfareEvents.register(ShootEvent.Post.class,
                event -> SuperbWarfareShots.onShootPost(event.getShooter(), event.getData()));
        // 区块读回来的实体也走这里；标记只打给主人正在开火的那一 tick 里进来的投射物，旧弹体基本碰不上
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> SuperbWarfareShots.onEntityJoin(entity));
        AmEntry.addDealtModifier(SuperbWarfareCombat::onHurt);
        ServerLivingEntityEvents.AFTER_DEATH.register(SuperbWarfareCombat::onDeath);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            SuperbWarfareShots.clear();
            SuperbWarfareCombat.clear();
        });
    }
}
