package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.compat.ftbquests.FtbQuestsCompat;
import com.flameforge.albionmastery.compat.ftbquests.neoforge.FtbQuestsNeoForge;
import com.flameforge.albionmastery.mastery.rank.MasteryRankTracker;
import net.neoforged.bus.api.IEventBus;

public final class FtbQuestsRegistration {

    private FtbQuestsRegistration() {
    }

    public static void register(IEventBus modBus) {
        // recheck 自己判 LOADED，没启用时是空操作，和以前直接调一样
        MasteryRankTracker.setQuestRechecker(FtbQuestsCompat::recheck);
        FtbQuestsNeoForge.init(modBus);
    }
}
