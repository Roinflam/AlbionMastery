package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.weapon.source.rules.IronsRules;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IronsRulesTest {

    private static final String COOLDOWN_TARGET = "io.redspace.ironsspellbooks.capabilities.magic.MagicManager";
    private static final String COOLDOWN_MIXIN = "com.flameforge.albionmastery.mixin.LegacySpellCooldownMixin";
    private static final String OTHER_MIXIN = "com.flameforge.albionmastery.mixin.TooltipsManaMixin";

    private static Map<String, String> install(String irons, String artifice) {
        Map<String, String> versions = new HashMap<>();
        if (irons != null) {
            versions.put(SourceGateRules.IRONS, irons);
        }
        if (artifice != null) {
            versions.put(SourceGateRules.IRONS_ARTIFICE, artifice);
        }
        SourceGate.replaceEnvironment(new SourceEnvironment() {
            @Override
            public String modVersion(String modId) {
                return versions.get(modId);
            }

            @Override
            public boolean hasClassFile(String modId, String className) {
                return false;
            }
        });
        return versions;
    }

    @Test
    void ironsTiers() {
        install("1.21-3.4.4", null);
        assertEquals(SourceStatus.Reason.OUT_OF_RANGE, SourceGate.status(SourceGateRules.IRONS).reason());

        install("1.21-3.8.0", null);
        assertEquals(IronsRules.TIER_LEGACY, SourceGate.tier(SourceGateRules.IRONS));
        install("1.21-3.8.10", null);
        assertEquals(IronsRules.TIER_LEGACY, SourceGate.tier(SourceGateRules.IRONS));
        install("1.21.1-3.14.0", null);
        assertEquals(IronsRules.TIER_LEGACY, SourceGate.tier(SourceGateRules.IRONS));
        install("1.21.1-3.14.2", null);
        assertEquals(IronsRules.TIER_CURRENT, SourceGate.tier(SourceGateRules.IRONS));
        install("1.21.1-3.16.3", null);
        assertEquals(IronsRules.TIER_CURRENT, SourceGate.tier(SourceGateRules.IRONS));
    }

    @Test
    void legacyCooldownMixinOnlyInLegacyTier() {
        install("1.21-3.8.10", null);
        assertTrue(SourceGateMixins.shouldApply(COOLDOWN_TARGET, COOLDOWN_MIXIN));
        assertTrue(SourceGateMixins.shouldApply("io.redspace.ironsspellbooks.util.TooltipsUtils", OTHER_MIXIN));

        install("1.21.1-3.16.3", null);
        assertFalse(SourceGateMixins.shouldApply(COOLDOWN_TARGET, COOLDOWN_MIXIN));
        assertTrue(SourceGateMixins.shouldApply("io.redspace.ironsspellbooks.util.TooltipsUtils", OTHER_MIXIN));

        install("1.21-3.4.4", null);
        assertNull(SourceGate.tier(SourceGateRules.IRONS));
        assertFalse(SourceGateMixins.shouldApply(COOLDOWN_TARGET, COOLDOWN_MIXIN));
        assertFalse(SourceGateMixins.shouldApply("io.redspace.ironsspellbooks.util.TooltipsUtils", OTHER_MIXIN));
    }

    @Test
    void artificeFromFirstSupportedRelease() {
        install(null, "1.21.1-1.1.1");
        assertTrue(SourceGate.isEnabled(SourceGateRules.IRONS_ARTIFICE));
        install(null, "1.21.1-1.2.0");
        assertTrue(SourceGate.isEnabled(SourceGateRules.IRONS_ARTIFICE));
        install(null, "1.21.1-1.1.0");
        assertFalse(SourceGate.isEnabled(SourceGateRules.IRONS_ARTIFICE));
    }
}
