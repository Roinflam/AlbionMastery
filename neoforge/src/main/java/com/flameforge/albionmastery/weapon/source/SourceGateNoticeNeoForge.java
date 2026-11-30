package com.flameforge.albionmastery.weapon.source;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

public final class SourceGateNoticeNeoForge {

    private SourceGateNoticeNeoForge() {
    }

    public static void register() {
        if (SourceGateNotice.logUnsupported()) {
            NeoForge.EVENT_BUS.addListener(SourceGateNoticeNeoForge::onLogin);
            NeoForge.EVENT_BUS.addListener(SourceGateNoticeNeoForge::onServerStopped);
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
