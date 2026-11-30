package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.compat.ftbquests.FtbQuestsCompat;
import com.flameforge.albionmastery.compat.ftbquests.forge.FtbQuestsForge;
import com.flameforge.albionmastery.mastery.rank.MasteryRankTracker;

public final class FtbQuestsRegistration {

    private FtbQuestsRegistration() {
    }

    public static void register() {
        // recheck 自己判 LOADED，没启用时是空操作，和以前直接调一样
        MasteryRankTracker.setQuestRechecker(FtbQuestsCompat::recheck);
        FtbQuestsForge.init();
    }
}
