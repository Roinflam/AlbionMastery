package com.flameforge.albionmastery.compat.ftbquests.forge;

import com.flameforge.albionmastery.compat.ftbquests.FtbQuestsCompat;
import com.flameforge.albionmastery.compat.ftbquests.client.FtbQuestsClient;
import com.flameforge.albionmastery.platform.Platform;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

public final class FtbQuestsForge {

    private FtbQuestsForge() {
    }

    public static void init() {
        if (!FtbQuestsCompat.LOADED) {
            return;
        }
        FMLJavaModLoadingContext.get().getModEventBus().addListener(FtbQuestsForge::onCommonSetup);
    }

    // 模组构造是并行的，登记推迟到通用初始化的主线程任务里
    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            FtbQuestsCompat.registerTaskType();
            if (Platform.get().isClient()) {
                FtbQuestsClient.init();
            }
        });
    }
}
