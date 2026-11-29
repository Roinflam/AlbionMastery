package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.compat.ftbquests.FtbQuestsCompat;

public final class FtbQuestsRegistration {

    private FtbQuestsRegistration() {
    }

    public static void register() {
        FtbQuestsCompat.init();
    }
}
