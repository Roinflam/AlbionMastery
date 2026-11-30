package com.flameforge.albionmastery.platform.fabric.client;

import com.flameforge.albionmastery.platform.ClientPlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import javax.annotation.Nullable;
import java.util.function.UnaryOperator;

public final class FabricClientPlatform implements ClientPlatform {

    @Nullable
    private static volatile UnaryOperator<Screen> configScreen;

    /** Mod Menu 的入口来取；没登记时返回 null，模组列表里就没有配置按钮。 */
    @Nullable
    public static UnaryOperator<Screen> configScreen() {
        return configScreen;
    }

    // 单人和局域网房主的服务端线程不是渲染线程
    @Override
    public boolean isClientLogicThread() {
        return Minecraft.getInstance().isSameThread();
    }

    @Override
    public void registerConfigScreen(UnaryOperator<Screen> factory) {
        configScreen = factory;
    }
}
