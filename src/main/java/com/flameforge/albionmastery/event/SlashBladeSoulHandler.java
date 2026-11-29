package com.flameforge.albionmastery.event;

import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.compat.SlashBladeSupport;
import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 拔刀剑的刀魂事件（1.4.44 起才有）。击杀者由 {@link SlashBladeCombatHandler#onXpDropStart} 先记下，
 * 刀魂事件本身只带刀。
 */
public final class SlashBladeSoulHandler {

    private SlashBladeSoulHandler() {
    }

    /**
     * 按特化倍率缩放这次加到刀上的刀魂数。带小数时按概率取整，长期平均正好是倍率。
     */
    @SubscribeEvent
    public static void onAddProudSoul(SlashBladeEvent.AddProudSoulEvent event) {
        ServerPlayer player = SlashBladeCombatHandler.soulPlayer();
        if (player == null || player.getMainHandItem() != event.getBlade() || event.getNewCount() <= 0) {
            return;
        }
        ResolvedWeapon blade = SlashBladeSupport.resolve(event.getBlade());
        if (blade == null) {
            return;
        }
        double factor = SpecializationEffects.forWeapon(player, blade).soulGain();
        if (factor == 1.0D) {
            return;
        }
        double scaled = event.getNewCount() * factor;
        int whole = (int) Math.floor(scaled);
        if (player.getRandom().nextDouble() < scaled - whole) {
            whole++;
        }
        event.setNewCount(Math.max(0, whole));
    }
}
