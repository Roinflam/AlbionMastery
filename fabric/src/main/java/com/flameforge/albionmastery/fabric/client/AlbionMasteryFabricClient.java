package com.flameforge.albionmastery.fabric.client;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.client.AmClientEntry;
import com.flameforge.albionmastery.client.screen.MasteryConfigScreen;
import com.flameforge.albionmastery.compat.ftbquests.client.FtbQuestsClient;
import com.flameforge.albionmastery.config.MasteryConfig;
import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeConfigRegistry;
import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeModConfigEvents;
import net.fabricmc.api.ClientModInitializer;
import net.neoforged.fml.config.ModConfig;

public final class AlbionMasteryFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // 客户端配置在注册的当下就读盘，回调要先挂上，不然第一次加载收不到
        NeoForgeModConfigEvents.loading(AmMod.MOD_ID).register(AlbionMasteryFabricClient::onConfigChanged);
        NeoForgeModConfigEvents.reloading(AmMod.MOD_ID).register(AlbionMasteryFabricClient::onConfigChanged);
        NeoForgeConfigRegistry.INSTANCE.register(AmMod.MOD_ID, ModConfig.Type.CLIENT, MasteryConfig.CLIENT_SPEC);

        // NeoForge 版在这之前挂铁魔法施法倍速的 tick / 清理钩子；Fabric 上没有铁魔法，不挂
        AmClientEntry.init();
        MasteryConfigScreen.register();
        FtbQuestsClient.init();
        FabricClientEvents.register();
    }

    private static void onConfigChanged(ModConfig config) {
        if (config.getSpec() == MasteryConfig.CLIENT_SPEC) {
            AmClientEntry.onClientConfigChanged();
        }
    }
}
