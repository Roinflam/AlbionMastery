package com.flameforge.albionmastery.fabric.compat;

import com.flameforge.albionmastery.compat.slashblade.SlashBladeCombat;
import com.flameforge.albionmastery.entry.AmEntry;
import com.flameforge.albionmastery.platform.Platform;
import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/**
 * 拔刀剑（SlashBlade: Refabricated）在 Fabric 上的入口，算数在 {@link SlashBladeCombat}。
 * Fabric 闸门只放行跟上游 1.9 以后的版本，拔刀技只听 PERFORM_SLASH_ART。
 */
final class SlashBladeFabricEvents {

    private SlashBladeFabricEvents() {
    }

    static void register() {
        AmEntry.addDealtModifier(SlashBladeCombat::onBladeHurt);
        SlashBladeEvent.PERFORM_SLASH_ART.register(event -> SlashBladeCombat.recordSlashArt(event.isCanceled(),
                event.getEntityLiving(), event.getType(), event.getComboState()));
        SlashBladeEvent.ADD_PROUD_SOUL.register(SlashBladeFabricEvents::onAddProudSoul);
        // ENTITY_LOAD 分不出区块读回来的实体；读回来的召唤剑多半已经没有射手，偶尔误标一次只影响倍率取哪一项
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) ->
                SlashBladeCombat.onSummonedSwordSpawn(entity, level, false));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                SlashBladeCombat.onLoggedOut(handler.getPlayer()));
    }

    private static void onAddProudSoul(SlashBladeEvent.AddProudSoulEvent event) {
        int count = event.getNewCount();
        int scaled = SlashBladeCombat.scaleProudSoul(holderOf(event.getBlade()), event.getBlade(), count);
        if (scaled != count) {
            event.setNewCount(scaled);
        }
    }

    // 刀魂事件只带刀。Refabricated 在自己的掉经验回调里发它，那个回调和这边没有先后保证，
    // 记不了击杀者；它传的就是击杀者主手那件物品，按同一个对象找回人
    @Nullable
    private static ServerPlayer holderOf(ItemStack blade) {
        MinecraftServer server = Platform.get().currentServer();
        if (server == null) {
            return null;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.getMainHandItem() == blade) {
                return player;
            }
        }
        return null;
    }
}
