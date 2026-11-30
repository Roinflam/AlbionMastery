package com.flameforge.albionmastery.weapon.source;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TinkersGateTest {

    private static void install(String platform, String version) {
        SourceGate.replaceEnvironment(new SourceEnvironment() {
            @Override
            public String modVersion(String modId) {
                return SourceGateRules.TINKERS.equals(modId) ? version : null;
            }

            @Override
            public boolean hasClassFile(String modId, String className) {
                return false;
            }

            @Override
            public String platform() {
                return platform;
            }
        });
    }

    @Test
    void forgeHasNoFloor() {
        install("forge", "3.11.2.DEV.GITBORK");
        assertTrue(SourceGate.isEnabled(SourceGateRules.TINKERS));
        install("forge", "3.5.0.12");
        assertTrue(SourceGate.isEnabled(SourceGateRules.TINKERS));
    }

    // Hephaestus 的版本串前面带游戏版本，后面是构建号
    @Test
    void hephaestusFrom364() {
        install("fabric", "1.20.1-3.6.4.305");
        assertTrue(SourceGate.isEnabled(SourceGateRules.TINKERS));
        install("fabric", "1.20.1-3.6.3.250");
        assertEquals(SourceStatus.Reason.OUT_OF_RANGE, SourceGate.status(SourceGateRules.TINKERS).reason());
    }
}
