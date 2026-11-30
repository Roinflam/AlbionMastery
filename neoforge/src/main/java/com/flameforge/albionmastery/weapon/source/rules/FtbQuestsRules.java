package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;

// 下限照原先依赖声明里的 [2101.1.38,)。
public final class FtbQuestsRules {

    private FtbQuestsRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.FTBQUESTS, "FTB Quests")
                .supports("2101.1.38", null);
    }
}
