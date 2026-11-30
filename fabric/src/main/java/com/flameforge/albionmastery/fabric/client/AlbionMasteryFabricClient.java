package com.flameforge.albionmastery.fabric.client;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.client.AmClientEntry;
import com.flameforge.albionmastery.client.screen.MasteryConfigScreen;
import com.flameforge.albionmastery.compat.ftbquests.client.FtbQuestsClient;
import com.flameforge.albionmastery.config.MasteryConfig;
import fuzs.forgeconfigapiport.api.config.v2.ForgeConfigRegistry;
import fuzs.forgeconfigapiport.api.config.v2.ModConfigEvents;
import net.fabricmc.api.ClientModInitializer;
import net.minecraftforge.fml.config.ModConfig;

public final class AlbionMasteryFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // 客户端配置在注册的当下就读盘，回调要先挂上，不然第一次加载收不到
        ModConfigEvents.loading(AmMod.MOD_ID).register(AlbionMasteryFabricClient::onConfigChanged);
        ModConfigEvents.reloading(AmMod.MOD_ID).register(AlbionMasteryFabricClient::onConfigChanged);
        ForgeConfigRegistry.INSTANCE.register(AmMod.MOD_ID, ModConfig.Type.CLIENT, MasteryConfig.CLIENT_SPEC);

        // Forge 版在这之前挂铁魔法施法倍速的 tick / 清理钩子；Fabric 上没有铁魔法，不挂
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
