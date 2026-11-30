package com.flameforge.albionmastery.platform.neoforge;

import com.flameforge.albionmastery.network.NetworkHandler;
import com.flameforge.albionmastery.platform.AmNet;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public final class NeoForgeAmNet implements AmNet {

    @Override
    public void sendToServer(Object message) {
        NetworkHandler.sendToServer((CustomPacketPayload) message);
    }

    @Override
    public void sendTo(ServerPlayer player, Object message) {
        NetworkHandler.sendTo(player, (CustomPacketPayload) message);
    }
}
