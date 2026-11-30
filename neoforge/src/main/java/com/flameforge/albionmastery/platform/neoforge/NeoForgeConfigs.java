package com.flameforge.albionmastery.platform.neoforge;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.MasteryConfigEvents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;

public final class NeoForgeConfigs {

    private NeoForgeConfigs() {
    }

    /** 在本模组构造期间调。CLIENT 那份 NeoForge 只在客户端读写，专用服上登记了也不会生成文件。 */
    public static void register(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, MasteryConfig.COMMON_SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, MasteryConfig.CLIENT_SPEC);
        modBus.addListener(NeoForgeConfigs::onLoading);
        modBus.addListener(NeoForgeConfigs::onReloading);
    }

    private static void onLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getType() == ModConfig.Type.COMMON) {
            MasteryConfigEvents.onCommonLoaded();
        }
    }

    private static void onReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getType() == ModConfig.Type.COMMON) {
            MasteryConfigEvents.onCommonReloaded();
        }
    }
}
