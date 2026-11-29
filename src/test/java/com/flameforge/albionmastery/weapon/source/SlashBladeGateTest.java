package com.flameforge.albionmastery.weapon.source;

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

    @Test
    void resharpedFromTwoPointZeroPointTwo() {
        for (String version : new String[]{"2.0.2-1.21.1", "2.0.3-1.21.1", "2.2.2-1.21.1"}) {
            install(version, true);
            assertEquals(SourceRule.DEFAULT_TIER, SourceGate.tier(SourceGateRules.SLASHBLADE), version);
        }
    }

    @Test
    void olderResharpedIsOutOfRange() {
        install("2.0.1-1.21.1", true);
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
