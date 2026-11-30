package com.flameforge.albionmastery.weapon.source.rules;

import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRule;
import com.flameforge.albionmastery.weapon.source.SourceVersion;

// 只按实体命名空间认，不调它的类；规则留着让各处统一问闸门。
public final class CustomNpcsRules {

    private CustomNpcsRules() {
    }

    public static SourceRule rule() {
        return SourceRule.of(SourceGateRules.CUSTOMNPCS, "CustomNPCs")
                .format(SourceVersion.Format.STRIP_GAME_PREFIX);
    }
}
