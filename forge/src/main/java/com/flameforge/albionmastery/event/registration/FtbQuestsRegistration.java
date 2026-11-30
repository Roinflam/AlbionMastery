package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.compat.ftbquests.forge.FtbQuestsForge;

public final class FtbQuestsRegistration {

    private FtbQuestsRegistration() {
    }

    public static void register() {
        FtbQuestsForge.init();
    }
}
