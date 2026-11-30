package com.flameforge.albionmastery.compat.ftbquests.neoforge;

import com.flameforge.albionmastery.compat.ftbquests.FtbQuestsCompat;
import com.flameforge.albionmastery.compat.ftbquests.client.FtbQuestsClient;
import com.flameforge.albionmastery.platform.Platform;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

// 留在 neoforge 模块，不进 shared/ftbquests
public final class FtbQuestsNeoForge {

    private FtbQuestsNeoForge() {
    }

    /** 模组构造时调。 */
    public static void init(IEventBus modBus) {
        if (!FtbQuestsCompat.LOADED) {
            return;
        }
        modBus.addListener(FtbQuestsNeoForge::onCommonSetup);
    }

    // 模组构造是并行的，登记推迟到通用初始化的主线程任务里，见 FtbQuestsCompat.registerTaskType
    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            FtbQuestsCompat.registerTaskType();
            if (Platform.get().isClient()) {
                FtbQuestsClient.init();
            }
        });
    }
}
