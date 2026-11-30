package com.flameforge.albionmastery.platform;

import net.minecraft.client.gui.screens.Screen;

import java.util.function.UnaryOperator;

/**
 * 只在客户端取用；专用服上一调就会去加载客户端类。
 */
public interface ClientPlatform {

    static ClientPlatform get() {
        return Holder.INSTANCE;
    }

    /**
     * 当前线程是不是客户端的逻辑线程。单人世界和局域网房主的服务端线程也在物理客户端上，
     * 两端都会触发的回调（物品属性行这类）要靠它分开。
     */
    boolean isClientLogicThread();

    /**
     * 登记模组列表里「配置」按钮打开的界面。传进来的是「上一级界面 → 配置界面」。
     * 没有配置入口的平台（Fabric 上没装 Mod Menu）什么都不做。
     */
    void registerConfigScreen(UnaryOperator<Screen> factory);

    final class Holder {
        static final ClientPlatform INSTANCE = Services.load(ClientPlatform.class);

        private Holder() {
        }
    }
}
