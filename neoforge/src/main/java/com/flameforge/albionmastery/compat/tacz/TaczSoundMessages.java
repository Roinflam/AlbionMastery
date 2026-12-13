package com.flameforge.albionmastery.compat.tacz;

import com.tacz.guns.network.message.ServerMessageSound;

// fabric 模块有一份同包同名的类，因为 TaCZ: Refabricated 把它改成了 record
public final class TaczSoundMessages {

    private TaczSoundMessages() {
    }

    public static String soundName(ServerMessageSound message) {
        return message.getSoundName();
    }

    public static float volume(ServerMessageSound message) {
        return message.getVolume();
    }
}
