package com.flameforge.albionmastery.platform.forge;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.MasteryConfigEvents;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;

public final class ForgeConfigs {

    private ForgeConfigs() {
    }

    /** 在本模组构造期间调。CLIENT 那份 Forge 只在客户端读写，专用服上登记了也不会生成文件。 */
    public static void register(IEventBus modBus) {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, MasteryConfig.COMMON_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, MasteryConfig.CLIENT_SPEC);
        modBus.addListener(ForgeConfigs::onLoading);
        modBus.addListener(ForgeConfigs::onReloading);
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
