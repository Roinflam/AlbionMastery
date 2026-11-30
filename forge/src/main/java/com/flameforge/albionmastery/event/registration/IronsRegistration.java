package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.weapon.compat.IronsSpellsSourceAdapter;
import com.flameforge.albionmastery.client.weapon.ClientSourceFactories;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.event.SpellCombatHandler;
import com.flameforge.albionmastery.event.SpellCooldownHandler;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.rules.IronsRules;
import net.minecraftforge.common.MinecraftForge;

public final class IronsRegistration {

    private static final String COOLDOWN_EVENT = "io/redspace/ironsspellbooks/api/events/SpellCooldownAddedEvent.class";

    private IronsRegistration() {
    }

    public static void register() {
        if (!SourceGate.isEnabled(SourceGateRules.IRONS)) {
            return;
        }
        SourceRegistry.register(new IronsSpellsSourceAdapter());
        if (Platform.get().isClient()) {
            SourceRegistry.registerClient(ClientSourceFactories::ironsSpells);
        }
        MinecraftForge.EVENT_BUS.register(SpellCombatHandler.class);
        // 旧版档的冷却由 LegacySpellCooldownMixin 接，和这里按同一个档判断，保证只开一条
        if (IronsRules.TIER_CURRENT.equals(SourceGate.tier(SourceGateRules.IRONS))) {
            if (SpellCombatHandler.class.getClassLoader().getResource(COOLDOWN_EVENT) != null) {
                MinecraftForge.EVENT_BUS.register(SpellCooldownHandler.class);
            } else {
                AmMod.LOGGER.warn("铁魔法缺少 SpellCooldownAddedEvent，法术冷却相关的特化不生效");
            }
        }
    }
}
