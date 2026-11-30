package com.flameforge.albionmastery.fabric.compat;

import com.flameforge.albionmastery.compat.tacz.TaczGunCombat;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;

/**
 * TACZ（TaCZ: Refabricated）命中、击杀回调在 Fabric 上的入口，算数在 {@link TaczGunCombat}。
 * 回调两端都会发（客户端那次用于表现层预测），只处理服务端那次。
 */
final class TaczFabricEvents {

    private TaczFabricEvents() {
    }

    static void register() {
        EntityHurtByGunEvent.PRE.register(TaczFabricEvents::onHurtPre);
        EntityKillByGunEvent.CALLBACK.register(TaczFabricEvents::onKill);
    }

    private static void onHurtPre(EntityHurtByGunEvent.Pre event) {
        if (!event.getLogicalSide().isServer()) {
            return;
        }
        Float amount = TaczGunCombat.onGunHit(event.getAttacker(), event.getHurtEntity(), event.getGunId(),
                event.getBaseAmount(), event.isHeadShot());
        if (amount != null) {
            event.setBaseAmount(amount);
        }
    }

    private static void onKill(EntityKillByGunEvent event) {
        if (!event.getLogicalSide().isServer()) {
            return;
        }
        TaczGunCombat.onGunKill(event.getAttacker(), event.getKilledEntity(), event.getGunId());
    }
}
