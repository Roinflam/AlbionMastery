package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

// 下限照原先依赖声明里的 [2001.4,)。
public final class FtbQuestsRules {

    private FtbQuestsRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.FTBQUESTS, "FTB Quests")
                .supports("2001.4", null);
    }
}
