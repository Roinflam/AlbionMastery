package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.event.SlashBladeCombatHandler;
import com.flameforge.albionmastery.event.SlashBladeSlashArtHandler;
import com.flameforge.albionmastery.event.SlashBladeSoulHandler;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateNeoForge;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.neoforged.neoforge.common.NeoForge;

/** 拔刀剑的 NeoForge 事件订阅；来源本身在 shared 的 {@code compat.slashblade.SlashBladeRegistration} 里登记。 */
public final class SlashBladeRegistration {

    private static final String EVENT = "mods.flammpfeil.slashblade.event.SlashBladeEvent$";

    private SlashBladeRegistration() {
    }

    public static void register() {
        if (!SourceGate.isEnabled(SourceGateRules.SLASHBLADE)) {
            return;
        }
        com.flameforge.albionmastery.compat.slashblade.SlashBladeRegistration.register();
        NeoForge.EVENT_BUS.register(SlashBladeCombatHandler.class);

        if (hasEvent("PerformSlashArtEvent")) {
            NeoForge.EVENT_BUS.register(SlashBladeSlashArtHandler.class);
        } else {
            AmMod.LOGGER.warn("[albionmastery] 未找到拔刀剑的拔刀技事件，拔刀技伤害倍率不生效");
        }
        if (hasEvent("AddProudSoulEvent")) {
            NeoForge.EVENT_BUS.register(SlashBladeSoulHandler.class);
        } else {
            AmMod.LOGGER.warn("[albionmastery] 未找到拔刀剑的刀魂事件，刀魂获取倍率不生效");
        }
    }

    // 只查类文件，不加载事件类
    private static boolean hasEvent(String simpleName) {
        return SourceGateNeoForge.INSTANCE.hasClassFile(SourceGateRules.SLASHBLADE, EVENT + simpleName);
    }
}
