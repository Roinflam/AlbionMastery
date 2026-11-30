package com.flameforge.albionmastery.platform;

import net.minecraft.server.level.ServerPlayer;

/**
 * 发网络包。包类和编码在本模组里，通道、包编号、版本握手由平台实现管。
 */
public interface AmNet {

    static AmNet get() {
        return Holder.INSTANCE;
    }

    /** 只在客户端调。 */
    void sendToServer(Object message);

    void sendTo(ServerPlayer player, Object message);

    final class Holder {
        static final AmNet INSTANCE = Services.load(AmNet.class);

        private Holder() {
        }
    }
}
