package com.flameforge.albionmastery.dev;

import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;

// 单独一个类，专用服上不会加载到这里引用的客户端类
final class DevMixinAuditClient {

    private DevMixinAuditClient() {
    }

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(DevMixinAuditClient::onScreenOpened);
    }

    private static void onScreenOpened(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof TitleScreen) {
            DevMixinAudit.runOnce("client title screen");
        }
    }
}
