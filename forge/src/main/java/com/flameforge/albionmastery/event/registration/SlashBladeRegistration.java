package com.flameforge.albionmastery.event.registration;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.event.SlashBladeChargeActionHandler;
import com.flameforge.albionmastery.event.SlashBladeCombatHandler;
import com.flameforge.albionmastery.event.SlashBladeSlashArtHandler;
import com.flameforge.albionmastery.event.SlashBladeSoulHandler;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateForge;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import com.flameforge.albionmastery.weapon.source.rules.SlashBladeRules;
import net.minecraftforge.common.MinecraftForge;

/** 拔刀剑的 Forge 事件订阅；来源本身在 shared 的 {@code compat.slashblade.SlashBladeRegistration} 里登记。 */
public final class SlashBladeRegistration {

    private static final String EVENT = "mods.flammpfeil.slashblade.event.SlashBladeEvent$";

    private SlashBladeRegistration() {
    }

    public static void register() {
        if (!SourceGate.isEnabled(SourceGateRules.SLASHBLADE)) {
            return;
        }
        com.flameforge.albionmastery.compat.slashblade.SlashBladeRegistration.register();
        MinecraftForge.EVENT_BUS.register(SlashBladeCombatHandler.class);

        // 两个拔刀技事件只能听一个：1.9 起 ChargeActionEvent 仍在，但不再是放拔刀技时发的
        String tier = SourceGate.tier(SourceGateRules.SLASHBLADE);
        boolean slashArt = false;
        if (SlashBladeRules.TIER_PERFORM_SLASH_ART.equals(tier)) {
            if (hasEvent("PerformSlashArtEvent")) {
                MinecraftForge.EVENT_BUS.register(SlashBladeSlashArtHandler.class);
                slashArt = true;
            }
        } else if (SlashBladeRules.TIER_CHARGE_ACTION.equals(tier)) {
            if (hasEvent("ChargeActionEvent") && SlashBladeChargeActionHandler.isUsable()) {
                MinecraftForge.EVENT_BUS.register(SlashBladeChargeActionHandler.class);
                slashArt = true;
            }
        }
        if (!slashArt) {
            AmMod.LOGGER.warn("[albionmastery] 未找到拔刀剑的拔刀技事件（版本档 {}），拔刀技伤害倍率不生效", tier);
        }

        if (hasEvent("AddProudSoulEvent")) {
            MinecraftForge.EVENT_BUS.register(SlashBladeSoulHandler.class);
        } else {
            AmMod.LOGGER.warn("[albionmastery] 未找到拔刀剑的刀魂事件，刀魂获取倍率不生效");
        }
    }

    // 只查类文件，不加载事件类
    private static boolean hasEvent(String simpleName) {
        return SourceGateForge.INSTANCE.hasClassFile(SourceGateRules.SLASHBLADE, EVENT + simpleName);
    }
}
