package com.flameforge.albionmastery.weapon.source;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

public final class SourceGateNoticeForge {

    private SourceGateNoticeForge() {
    }

    public static void register() {
        if (SourceGateNotice.logUnsupported()) {
            MinecraftForge.EVENT_BUS.addListener(SourceGateNoticeForge::onLogin);
            MinecraftForge.EVENT_BUS.addListener(SourceGateNoticeForge::onServerStopped);
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SourceGateNotice.onLogin(player);
        }
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        SourceGateNotice.clear();
    }
}
