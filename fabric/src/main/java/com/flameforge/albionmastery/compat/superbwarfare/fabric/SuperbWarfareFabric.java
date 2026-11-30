package com.flameforge.albionmastery.compat.superbwarfare.fabric;

import com.atsuishio.superbwarfare.event.custom.ShootCallback;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareCombat;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfarePlatform;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareShots;
import com.flameforge.albionmastery.entry.AmEntry;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

/**
 * Superb Warfare ReFabricated 的入口。它的 {@code ShootEvent} 不再走事件总线，改由 {@link ShootCallback} 的
 * {@code PRE} / {@code POST} 发（{@code GunItem.beforeShoot} / {@code afterShoot}，只在服务端）。
 * 受伤借 {@link AmEntry} 攻击方那一层，位置和 Forge 上受伤事件 HIGH 那一层相同。
 */
public final class SuperbWarfareFabric implements SuperbWarfarePlatform {

    @Override
    public void registerEvents() {
        ShootCallback.PRE.register(event -> SuperbWarfareShots.onShootPre(event.getShooter(), event.getData()));
        ShootCallback.POST.register(event -> SuperbWarfareShots.onShootPost(event.getShooter(), event.getData()));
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
