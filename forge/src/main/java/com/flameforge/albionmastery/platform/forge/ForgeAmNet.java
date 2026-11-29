package com.flameforge.albionmastery.platform.forge;

import com.flameforge.albionmastery.network.NetworkHandler;
import com.flameforge.albionmastery.platform.AmNet;
import net.minecraft.server.level.ServerPlayer;

public final class ForgeAmNet implements AmNet {

    @Override
    public void sendToServer(Object message) {
        NetworkHandler.sendToServer(message);
    }

    @Override
    public void sendTo(ServerPlayer player, Object message) {
        NetworkHandler.sendTo(player, message);
    }
}
