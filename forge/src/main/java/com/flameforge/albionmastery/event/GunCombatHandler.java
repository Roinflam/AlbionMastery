package com.flameforge.albionmastery.event;

import com.flameforge.albionmastery.compat.tacz.TaczGunCombat;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;

// 伤害加成走 EntityHurtByGunEvent.Pre 直接改基础伤害，这是 TACZ 提供的注入点；事件两端都触发，客户端那次用于表现层预测，只处理服务端
// 签名里有 TACZ 的事件类，没装时不能让事件总线去反射，所以不用 @Mod.EventBusSubscriber，由登记类判断装了才手动注册
public final class GunCombatHandler {

    private GunCombatHandler() {
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityHurtByGun(EntityHurtByGunEvent.Pre event) {
        if (event.getLogicalSide() != LogicalSide.SERVER) {
            return;
        }
        Float amount = TaczGunCombat.onGunHit(event.getAttacker(), event.getHurtEntity(), event.getGunId(),
                event.getBaseAmount(), event.isHeadShot());
        if (amount != null) {
            event.setBaseAmount(amount);
        }
    }

    @SubscribeEvent
    public static void onEntityKillByGun(EntityKillByGunEvent event) {
        if (event.getLogicalSide() != LogicalSide.SERVER) {
            return;
        }
        TaczGunCombat.onGunKill(event.getAttacker(), event.getKilledEntity(), event.getGunId());
    }
}
