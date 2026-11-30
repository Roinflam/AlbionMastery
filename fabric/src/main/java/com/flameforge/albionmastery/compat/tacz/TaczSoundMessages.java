package com.flameforge.albionmastery.compat.tacz;

import com.tacz.guns.network.message.ServerMessageSound;

/** TaCZ: Refabricated 1.21.1 的服务端音效包是 record，音效字段包在 messageSound 里。neoforge 模块有一份同包同名的类。 */
public final class TaczSoundMessages {

    private TaczSoundMessages() {
    }

    public static String soundName(ServerMessageSound message) {
        return message.messageSound().soundName();
    }

    public static float volume(ServerMessageSound message) {
        return message.messageSound().volume();
    }
}
