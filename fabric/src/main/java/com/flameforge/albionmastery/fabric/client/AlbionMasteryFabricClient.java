package com.flameforge.albionmastery.fabric.client;

import com.flameforge.albionmastery.client.AmClientEntry;
import com.flameforge.albionmastery.client.screen.MasteryConfigScreen;
import com.flameforge.albionmastery.compat.ftbquests.client.FtbQuestsClient;
import net.fabricmc.api.ClientModInitializer;

public final class AlbionMasteryFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // TODO CLIENT 配置：先挂 FCAP 回调（判 CLIENT_SPEC 后转调 AmClientEntry.onClientConfigChanged），再登记

        // Forge 版在这之前挂铁魔法施法倍速的 tick / 清理钩子；Fabric 上没有铁魔法，不挂
        AmClientEntry.init();
        MasteryConfigScreen.register();
        FtbQuestsClient.init();
        FabricClientEvents.register();
    }
}
