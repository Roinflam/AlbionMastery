package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.weapon.source.rules.SlashBladeRules;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class SlashBladeGateTest {

    private static final String DEFINITION = "mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition";

    private static void install(String version, boolean withDefinition) {
        Set<String> classes = withDefinition ? Set.of(DEFINITION) : Set.of();
        SourceGate.replaceEnvironment(new SourceEnvironment() {
            @Override
            public String modVersion(String modId) {
                return SourceGateRules.SLASHBLADE.equals(modId) ? version : null;
            }

            @Override
            public boolean hasClassFile(String modId, String className) {
                return classes.contains(className);
            }
        });
    }

    private static String tierOf(String version) {
        install(version, true);
        return SourceGate.tier(SourceGateRules.SLASHBLADE);
    }

    @Test
    void tiersSplitAtOnePointNine() {
        assertEquals(SlashBladeRules.TIER_CHARGE_ACTION, tierOf("1.4.44"));
        assertEquals(SlashBladeRules.TIER_CHARGE_ACTION, tierOf("1.7.56"));
        assertEquals(SlashBladeRules.TIER_CHARGE_ACTION, tierOf("1.8.62"));
        assertEquals(SlashBladeRules.TIER_PERFORM_SLASH_ART, tierOf("1.9.63"));
        assertEquals(SlashBladeRules.TIER_PERFORM_SLASH_ART, tierOf("1.9.67"));
        assertEquals(SlashBladeRules.TIER_PERFORM_SLASH_ART, tierOf("1.10.0"));
    }

    @Test
    void olderResharpedIsOutOfRange() {
        install("1.3.43", true);
        SourceStatus status = SourceGate.status(SourceGateRules.SLASHBLADE);
        assertEquals(SourceStatus.Reason.OUT_OF_RANGE, status.reason());
        assertNull(SourceGate.tier(SourceGateRules.SLASHBLADE));
    }

    @Test
    void originalSlashBladeIsNotEnabled() {
        // 原版 SlashBlade 同 modid，版本号 0.0.x～0.1.2，没有定义表类
        install("0.1.2", false);
        assertFalse(SourceGate.isEnabled(SourceGateRules.SLASHBLADE));
        assertEquals(SourceStatus.State.UNSUPPORTED, SourceGate.status(SourceGateRules.SLASHBLADE).state());
    }
}
