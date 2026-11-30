package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.weapon.source.rules.SlashBladeRules;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SlashBladeGateTest {

    private static final String DEFINITION = "mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition";

    private static void install(String version, boolean withDefinition) {
        install(version, withDefinition, "forge");
    }

    private static void install(String version, boolean withDefinition, String platform) {
        Set<String> classes = withDefinition ? Set.of(DEFINITION) : Set.of();
        SourceGate.replaceEnvironment(new SourceEnvironment() {
            @Override
            public String platform() {
                return platform;
            }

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
    void refabricatedUsesEmbeddedUpstreamVersion() {
        install("1.20.1-1.4.0-Resharped-1.9.65", true, "fabric");
        assertTrue(SourceGate.isEnabled(SourceGateRules.SLASHBLADE));
        assertEquals(SlashBladeRules.TIER_PERFORM_SLASH_ART, SourceGate.tier(SourceGateRules.SLASHBLADE));

        // 跟上游 1.8.61 的旧移植线
        install("1.20.1-1.3.4-Resharped-1.8.61", true, "fabric");
        assertEquals(SourceStatus.Reason.OUT_OF_RANGE, SourceGate.status(SourceGateRules.SLASHBLADE).reason());

        // Forge 上的区间不受 Fabric 那条影响
        install("1.8.62", true, "forge");
        assertTrue(SourceGate.isEnabled(SourceGateRules.SLASHBLADE));
    }

    @Test
    void originalSlashBladeIsNotEnabled() {
        // 原版 SlashBlade 同 modid，版本号 0.0.x～0.1.2，没有定义表类
        install("0.1.2", false);
        assertFalse(SourceGate.isEnabled(SourceGateRules.SLASHBLADE));
        assertEquals(SourceStatus.State.UNSUPPORTED, SourceGate.status(SourceGateRules.SLASHBLADE).state());
    }
}
