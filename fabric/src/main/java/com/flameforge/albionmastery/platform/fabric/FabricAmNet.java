package com.flameforge.albionmastery.platform.fabric;

import com.flameforge.albionmastery.platform.AmNet;
import net.minecraft.server.level.ServerPlayer;

public final class FabricAmNet implements AmNet {

    // TODO 单频道 albionmastery:main（负载首字节是包编号，其后同 Forge 的编码）和登录阶段的协议号握手；
    //  构造时照 NetworkHandler.PACKETS 登记接收端，NetworkHandler.register() 在主入口里调

    @Override
    public void sendToServer(Object message) {
    }

    @Override
    public void sendTo(ServerPlayer player, Object message) {
    }
}
