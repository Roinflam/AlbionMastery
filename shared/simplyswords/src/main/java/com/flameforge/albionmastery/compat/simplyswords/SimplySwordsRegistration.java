package com.flameforge.albionmastery.compat.simplyswords;

import com.flameforge.albionmastery.client.weapon.ClientSources;
import com.flameforge.albionmastery.event.CommonEventHandler;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;

public final class SimplySwordsRegistration {

    // 专精界面里排在原版近战（900）前面
    private static final int CLIENT_ORDER = 850;

    private SimplySwordsRegistration() {
    }

    public static void register() {
        if (!SourceGate.isEnabled(SourceGateRules.SIMPLY_SWORDS)) {
            return;
        }
        SourceRegistry.register(new SimplySwordsSourceAdapter());
        // 适配器和老存档迁移必须一起上：只有适配器的话物品立刻改归新来源，老进度看上去清零
        CommonEventHandler.addLoginTask(SimplySwordsMigration::onLogin);
        if (Platform.get().isClient()) {
            SourceRegistry.registerClient(() -> ClientSources.simple(WeaponKeys.PROVIDER_SIMPLY_SWORDS, CLIENT_ORDER,
                    SimplySwordsProvider.INSTANCE));
        }
    }
}
