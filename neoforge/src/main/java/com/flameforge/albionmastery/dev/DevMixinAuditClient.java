package com.flameforge.albionmastery.dev;

import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

// 单独一个类：专用服不能加载到这里引用的客户端类
final class DevMixinAuditClient {

    private DevMixinAuditClient() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(DevMixinAuditClient::onScreenOpened);
    }

    private static void onScreenOpened(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof TitleScreen) {
            DevMixinAudit.runOnce("client title screen");
        }
    }
}
