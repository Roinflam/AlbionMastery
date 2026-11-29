package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.compat.ftbquests.FtbQuestsCompat;
import net.neoforged.bus.api.IEventBus;

public final class FtbQuestsRegistration {

    private FtbQuestsRegistration() {
    }

    public static void register(IEventBus modBus) {
        FtbQuestsCompat.init(modBus);
    }
}
