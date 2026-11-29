package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.weapon.source.rules.TaczRules;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaczLrTierTest {

    private static final String MKGSA = "com.tacz.guns.item.ModernKineticGunScriptAPI";
    private static final String SOUND = "com.tacz.guns.client.sound.SoundPlayManager";
    private static final String MIXIN = "com.flameforge.albionmastery.mixin.";

    private static void install(String modId, String version) {
        install(modId, version, null);
    }

    private static void install(String modId, String version, String playerAnimator) {
        Map<String, String> versions = new HashMap<>();
        versions.put(modId, version);
        if (playerAnimator != null) {
            versions.put(SourceGateRules.PLAYER_ANIMATOR, playerAnimator);
        }
        SourceGate.replaceEnvironment(new SourceEnvironment() {
            @Override
            public String modVersion(String id) {
                return versions.get(id);
            }

            @Override
            public boolean hasClassFile(String id, String className) {
                return false;
            }
        });
    }

    private static boolean applies(String target, String mixin) {
        return SourceGateMixins.shouldApply(target, MIXIN + mixin);
    }

    @Test
    void taczTiers() {
        String[][] cases = {
                {"1.1.6-hotfix-r5", TaczRules.TIER_115},
                {"1.1.8-hotfix-r7", TaczRules.TIER_118},
                {"1.2.0", TaczRules.TIER_120},
                {"1.2.0-hotfix", TaczRules.TIER_120},
                {"1.3.0", TaczRules.TIER_120},
        };
        for (String[] c : cases) {
            install("tacz", c[0]);
            assertTrue(SourceGate.isEnabled(SourceGateRules.TACZ), c[0]);
            assertEquals(c[1], SourceGate.tier(SourceGateRules.TACZ), c[0]);
        }
        install("tacz", "1.1.5");
        assertEquals(SourceStatus.Reason.OUT_OF_RANGE, SourceGate.status(SourceGateRules.TACZ).reason());
        assertNull(SourceGate.tier(SourceGateRules.TACZ));
        assertFalse(applies(MKGSA, "GunHandlingMixin"));
    }

    @Test
    void exactlyOneShootAndSoundVariantPerVersion() {
        String[] shoot = {"GunShootMixin115", "GunSpreadMixin"};
        String[] sound = {"GunSoundMixinPort", "GunSoundMixin"};
        for (String version : new String[]{"1.1.6-hotfix-r5", "1.1.8-hotfix-r7", "1.2.0", "1.2.0-hotfix"}) {
            install("tacz", version);
            int n = 0;
            for (String m : shoot) {
                n += applies(MKGSA, m) ? 1 : 0;
            }
            assertEquals(1, n, version);
            assertEquals(applies(MKGSA, "GunSpreadMixin"), applies(MKGSA, "GunBulletSpeedMixin"), version);
            n = 0;
            for (String m : sound) {
                n += applies(SOUND, m) ? 1 : 0;
            }
            assertEquals(1, n, version);
            assertTrue(applies(MKGSA, "GunHandlingMixin"), version);
        }
        install("tacz", "1.1.8-hotfix-r7");
        assertTrue(applies(SOUND, "GunSoundMixinPort"));
        install("tacz", "1.2.0-hotfix");
        assertTrue(applies(SOUND, "GunSoundMixin"));
    }

    @Test
    void lrFromFirstRelease() {
        String idle = "me.xjqsh.lrtactical.compat.player_animator.IdleAnimationHandler";
        String combat = "me.xjqsh.lrtactical.capability.CombatProperties";
        install("lrtactical", "0.4.2");
        assertFalse(SourceGate.isEnabled(SourceGateRules.LRTACTICAL));
        assertFalse(applies(combat, "MeleeAttackSpeedMixin"));
        for (String version : new String[]{"0.4.3", "0.4.4"}) {
            install("lrtactical", version);
            assertEquals(SourceRule.DEFAULT_TIER, SourceGate.tier(SourceGateRules.LRTACTICAL), version);
            assertTrue(applies(combat, "MeleeAttackSpeedMixin"), version);
            assertFalse(applies(idle, "LrTacticalIdleAnimationMixin"), version);
            install("lrtactical", version, "2.0.1+1.21.1");
            assertTrue(applies(idle, "LrTacticalIdleAnimationMixin"), version);
        }
    }
}
