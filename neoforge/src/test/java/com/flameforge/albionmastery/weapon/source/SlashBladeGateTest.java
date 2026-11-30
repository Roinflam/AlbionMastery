package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.weapon.source.rules.TaczRules;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class SlashBladeGateTest {

    private static final String DEFINITION = "mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition";

    private static void install(String version, boolean withDefinition) {
        install(version, withDefinition, "neoforge");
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

    @Test
    void refabricatedUsesEmbeddedUpstreamVersion() {
        install("1.21.1-1.5.1-Resharped-2.0.5", true, "fabric");
        assertEquals(SourceRule.DEFAULT_TIER, SourceGate.tier(SourceGateRules.SLASHBLADE));
        // 1.4.x 跟的是 1.20.1 的上游，刀状态的取法对不上
        install("1.21.1-1.4.5-Resharped-1.9.65", true, "fabric");
        assertEquals(SourceStatus.Reason.OUT_OF_RANGE, SourceGate.status(SourceGateRules.SLASHBLADE).reason());
        // NeoForge 上的区间不受 Fabric 那条影响
        install("2.0.2-1.21.1", true, "neoforge");
        assertEquals(SourceRule.DEFAULT_TIER, SourceGate.tier(SourceGateRules.SLASHBLADE));
    }

    @Test
    void taczOnFabricNeedsUpstreamOnePointTwo() {
        SourceGate.replaceEnvironment(new SourceEnvironment() {
            @Override
            public String platform() {
                return "fabric";
            }

            @Override
            public String modVersion(String modId) {
                return SourceGateRules.TACZ.equals(modId) ? "1.21.1-0.7.1-forge1.1.8-hotfix2" : null;
            }

            @Override
            public boolean hasClassFile(String modId, String className) {
                return true;
            }
        });
        assertEquals(SourceStatus.Reason.OUT_OF_RANGE, SourceGate.status(SourceGateRules.TACZ).reason());
        SourceGate.replaceEnvironment(new SourceEnvironment() {
            @Override
            public String platform() {
                return "fabric";
            }

            @Override
            public String modVersion(String modId) {
                return SourceGateRules.TACZ.equals(modId) ? "1.0.1-neo1.2.0-hotfix+mc1.21.1" : null;
            }

            @Override
            public boolean hasClassFile(String modId, String className) {
                return true;
            }
        });
        assertEquals(TaczRules.TIER_120, SourceGate.tier(SourceGateRules.TACZ));
    }
}
