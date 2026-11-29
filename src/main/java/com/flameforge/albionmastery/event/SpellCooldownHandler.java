package com.flameforge.albionmastery.event;

import io.redspace.ironsspellbooks.api.events.SpellCooldownAddedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

// SpellCooldownAddedEvent 是 3.15 才有的，单独成类，旧版不注册它（整类注册时缺事件类会直接失败）。
public final class SpellCooldownHandler {

    private SpellCooldownHandler() {
    }

    @SubscribeEvent
    public static void onSpellCooldown(SpellCooldownAddedEvent.Pre event) {
        if (event.isCanceled() || event.getEntity() == null) {
            return;
        }
        if (SpellCombatHandler.consumeEchoCooldown(event.getEntity(), event.getSpell(), event.getCastSource())) {
            event.setCanceled(true);
            return;
        }
        int scaled = SpellCombatHandler.cooldownFor(event.getEntity(), event.getSpell(), event.getEffectiveCooldown());
        if (scaled != event.getEffectiveCooldown()) {
            event.setEffectiveCooldown(scaled);
        }
    }
}
