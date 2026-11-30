package com.flameforge.albionmastery.compat.spellengine;

import com.flameforge.albionmastery.client.weapon.ClientSources;
import com.flameforge.albionmastery.compat.spellengine.client.SpellEngineProvider;
import com.flameforge.albionmastery.entry.AmEntry;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import net.spell_engine.api.spell.event.SpellEvents;

public final class SpellEngineRegistration {

    // 专精界面里排在新生魔艺（600）后面
    private static final int CLIENT_ORDER = 650;

    private SpellEngineRegistration() {
    }

    public static void register() {
        if (!SourceGate.isEnabled(SourceGateRules.SPELL_ENGINE)) {
            return;
        }
        SourceRegistry.register(new SpellEngineSourceAdapter());
        SpellEvents.SPELL_CAST.register(SpellEngineSupport::onSpellCast);
        SpellEvents.PROJECTILE_SHOOT.register(SpellEngineSupport::onProjectileShoot);
        AmEntry.addDealtModifier(SpellEngineDamage::onMeleeSkillHurt);
        if (Platform.get().isClient()) {
            SourceRegistry.registerClient(() -> ClientSources.simple(WeaponKeys.PROVIDER_SPELL_ENGINE, CLIENT_ORDER,
                    SpellEngineProvider.INSTANCE));
        }
    }
}
