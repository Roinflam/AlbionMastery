package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.weapon.source.rules.LrTacticalRules;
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
        Map<String, String> versions = new HashMap<>();
        versions.put(modId, version);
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
                {"1.1.4-hotfix", TaczRules.TIER_114},
                {"1.1.4", TaczRules.TIER_114},
                {"1.1.5", TaczRules.TIER_115},
                {"1.1.6-hotfix", TaczRules.TIER_115},
                {"1.1.7-hotfix2", TaczRules.TIER_117},
                {"1.1.8-hotfix", TaczRules.TIER_118},
                {"1.1.8-hotfix2", TaczRules.TIER_118},
                {"1.2.0-hotfix", TaczRules.TIER_120},
                {"1.3.0", TaczRules.TIER_120},
        };
        for (String[] c : cases) {
            install("tacz", c[0]);
            assertTrue(SourceGate.isEnabled(SourceGateRules.TACZ), c[0]);
            assertEquals(c[1], SourceGate.tier(SourceGateRules.TACZ), c[0]);
        }
        install("tacz", "1.0.3");
        assertEquals(SourceStatus.Reason.OUT_OF_RANGE, SourceGate.status(SourceGateRules.TACZ).reason());
        assertNull(SourceGate.tier(SourceGateRules.TACZ));
        assertFalse(applies(MKGSA, "tacz.GunHandlingMixin"));
    }

    @Test
    void exactlyOneShootVariantPerVersion() {
        String[] shoot = {"GunShootMixin114", "GunShootMixin115", "tacz.GunSpreadMixin"};
        String[] sound = {"GunSoundMixin", "tacz.GunSoundMixin120"};
        for (String version : new String[]{"1.1.4-hotfix", "1.1.6-hotfix", "1.1.7-hotfix2", "1.1.8-hotfix", "1.2.0-hotfix"}) {
            install("tacz", version);
            int n = 0;
            for (String m : shoot) {
                n += applies(MKGSA, m) ? 1 : 0;
            }
            assertEquals(1, n, version);
            assertEquals(applies(MKGSA, "tacz.GunSpreadMixin"), applies(MKGSA, "tacz.GunBulletSpeedMixin"), version);
            n = 0;
            for (String m : sound) {
                n += applies(SOUND, m) ? 1 : 0;
            }
            assertEquals(1, n, version);
            assertTrue(applies(MKGSA, "tacz.GunHandlingMixin"), version);
        }
        install("tacz", "1.2.0-hotfix");
        assertTrue(applies("com.tacz.guns.client.resource.pojo.display.SoundData", "tacz.GunSoundDataMixin"));
        install("tacz", "1.1.8-hotfix");
        assertFalse(applies("com.tacz.guns.client.resource.pojo.display.SoundData", "tacz.GunSoundDataMixin"));
    }

    @Test
    void oneVariantPer11xSplit() {
        String data = "com.tacz.guns.resource.pojo.data.gun.GunData";
        String hud = "com.tacz.guns.client.gui.overlay.GunHudOverlay";
        String local = "com.tacz.guns.client.gameplay.LocalPlayerShoot";
        String runner = "com.tacz.guns.api.client.animation.ObjectAnimationRunner";
        String[][] cases = {
                // 版本, 1.1.4 射速, 5 参 HUD, 5 参点射, nanoTime 动画
                {"1.1.4-hotfix", "1", "0", "1", "1"},
                {"1.1.6-hotfix", "0", "1", "1", "1"},
                {"1.1.7-hotfix2", "0", "1", "1", "1"},
                {"1.1.8-hotfix", "0", "1", "0", "1"},
                {"1.2.0-hotfix", "0", "0", "0", "0"},
        };
        for (String[] c : cases) {
            install("tacz", c[0]);
            assertEquals(c[1].equals("1"), applies(data, "GunFireRateMixin114"), c[0]);
            assertEquals(c[2].equals("1"), applies(hud, "GunHudAmmoMixin115"), c[0]);
            assertEquals(c[3].equals("1"), applies(local, "LocalBurstRateMixin114"), c[0]);
            assertEquals(c[4].equals("1"), applies(runner, "ObjectAnimationRunnerMixin11x"), c[0]);
            assertTrue(applies(data, "tacz.GunFireRateMixin"), c[0]);
            assertTrue(applies(runner, "tacz.ObjectAnimationRunnerMixin"), c[0]);
        }
    }

    @Test
    void lrTiers() {
        String idle = "me.xjqsh.lrtactical.compat.player_animator.IdleAnimationHandler";
        String combat = "me.xjqsh.lrtactical.capability.CombatProperties";
        install("lrtactical", "0.2.3");
        assertFalse(SourceGate.isEnabled(SourceGateRules.LRTACTICAL));
        for (String version : new String[]{"0.2.4", "0.3.0"}) {
            install("lrtactical", version);
            assertEquals(LrTacticalRules.TIER_02, SourceGate.tier(SourceGateRules.LRTACTICAL), version);
            assertTrue(applies(combat, "MeleeAttackSpeedMixin"), version);
            assertFalse(applies(idle, "LrTacticalIdleAnimationMixin"), version);
        }
        for (String version : new String[]{"0.4.1", "0.4.3"}) {
            install("lrtactical", version);
            assertEquals(LrTacticalRules.TIER_04, SourceGate.tier(SourceGateRules.LRTACTICAL), version);
            assertTrue(applies(combat, "MeleeAttackSpeedMixin"), version);
        }
    }
}
