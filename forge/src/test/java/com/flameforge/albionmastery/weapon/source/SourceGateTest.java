package com.flameforge.albionmastery.weapon.source;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SourceGateTest {

    private static final class FakeEnvironment implements SourceEnvironment {
        final Map<String, String> versions = new HashMap<>();
        final Set<String> classes = new HashSet<>();
        String platform = "forge";

        @Override
        public String modVersion(String modId) {
            return versions.get(modId);
        }

        @Override
        public boolean hasClassFile(String modId, String className) {
            return classes.contains(className);
        }

        @Override
        public String platform() {
            return platform;
        }
    }

    private static FakeEnvironment install() {
        FakeEnvironment env = new FakeEnvironment();
        SourceGate.replaceEnvironment(env);
        return env;
    }

    @Test
    void absentEnabledUnsupported() {
        FakeEnvironment env = install();
        env.versions.put("tacz", "1.1.7-hotfix2");
        env.versions.put("irons_spellbooks", "1.20.1-3.4.0");
        assertEquals(SourceStatus.State.ENABLED, SourceGate.status(SourceGateRules.TACZ).state());
        assertEquals(SourceStatus.State.ABSENT, SourceGate.status(SourceGateRules.LRTACTICAL).state());
        SourceStatus irons = SourceGate.status(SourceGateRules.IRONS);
        assertEquals(SourceStatus.State.UNSUPPORTED, irons.state());
        assertEquals(SourceStatus.Reason.OUT_OF_RANGE, irons.reason());
        assertEquals(1, SourceGate.unsupported().size());
    }

    @Test
    void slashBladeNeedsProbeClass() {
        FakeEnvironment env = install();
        env.versions.put("slashblade", "1.9.65");
        assertEquals(SourceStatus.Reason.PROBE_MISSING, SourceGate.status(SourceGateRules.SLASHBLADE).reason());

        env = install();
        env.versions.put("slashblade", "1.9.65");
        env.classes.add("mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition");
        assertTrue(SourceGate.isEnabled(SourceGateRules.SLASHBLADE));
    }

    @Test
    void unreadableVersion() {
        FakeEnvironment env = install();
        env.versions.put("tacz", "${file.jarVersion}");
        assertEquals(SourceStatus.Reason.VERSION_UNREADABLE, SourceGate.status(SourceGateRules.TACZ).reason());
    }

    @Test
    void mixinsFollowTheGate() {
        FakeEnvironment env = install();
        env.versions.put("tacz", "1.0.3");
        env.versions.put("irons_spellbooks", "1.20.1-3.16.2");
        assertFalse(SourceGateMixins.shouldApply("com.tacz.guns.resource.pojo.data.gun.GunData",
                "com.flameforge.albionmastery.mixin.tacz.GunFireRateMixin"));
        assertTrue(SourceGateMixins.shouldApply("io.redspace.ironsspellbooks.api.spells.AbstractSpell",
                "com.flameforge.albionmastery.mixin.AbstractSpellPowerMixin"));
        // Geomancy Plus 要铁魔法启用且自己也装着
        assertFalse(SourceGateMixins.shouldApply("com.gametechbc.gtbcs_geomancy_plus.spells.geo.SeismicSurfSpell",
                "com.flameforge.albionmastery.mixin.range.SeismicSurfSpellRangeMixin"));
        // 原版目标不归任何来源
        assertTrue(SourceGateMixins.shouldApply("net.minecraft.world.item.CrossbowItem",
                "com.flameforge.albionmastery.mixin.CrossbowDrawMixin"));
    }

    @Test
    void playerAnimatorTargetsNeedBothMods() {
        FakeEnvironment env = install();
        env.versions.put("tacz", "1.1.7-hotfix2");
        String target = "com.tacz.guns.compat.playeranimator.animation.AnimationManager";
        String mixin = "com.flameforge.albionmastery.mixin.tacz.GunThirdPersonAnimMixin";
        assertFalse(SourceGateMixins.shouldApply(target, mixin));
        env.versions.put("playeranimator", "1.0.2-rc1+1.20");
        assertTrue(SourceGateMixins.shouldApply(target, mixin));
    }

    @Test
    void pointBlankFloorDependsOnPlatform() {
        FakeEnvironment env = install();
        env.versions.put("pointblank", "1.9.6");
        env.classes.add("com.vicmatskiv.pointblank.item.HurtingItem");
        assertTrue(SourceGate.isEnabled(SourceGateRules.POINT_BLANK));

        env = install();
        env.platform = "fabric";
        env.versions.put("pointblank", "1.9.6");
        env.classes.add("com.vicmatskiv.pointblank.item.HurtingItem");
        assertEquals(SourceStatus.Reason.OUT_OF_RANGE, SourceGate.status(SourceGateRules.POINT_BLANK).reason());

        env = install();
        env.platform = "fabric";
        env.versions.put("pointblank", "1.11.1");
        env.classes.add("com.vicmatskiv.pointblank.item.HurtingItem");
        assertTrue(SourceGate.isEnabled(SourceGateRules.POINT_BLANK));
    }

    @Test
    void superbWarfareVersionWithGamePrefix() {
        FakeEnvironment env = install();
        env.versions.put("superbwarfare", "0.8.9.2");
        env.classes.add("com.atsuishio.superbwarfare.api.event.ShootEvent");
        assertEquals("t08892", SourceGate.tier(SourceGateRules.SUPERB_WARFARE));

        env = install();
        env.platform = "fabric";
        env.versions.put("superbwarfare", "1.20.1-0.8.9.2-08a12e7fa2");
        env.classes.add("com.atsuishio.superbwarfare.api.event.ShootEvent");
        assertTrue(SourceGate.isEnabled(SourceGateRules.SUPERB_WARFARE));
        assertEquals("t08892", SourceGate.tier(SourceGateRules.SUPERB_WARFARE));
        assertTrue(SourceGateMixins.shouldApply("com.atsuishio.superbwarfare.event.GunEventHandler",
                "com.flameforge.albionmastery.mixin.superbwarfare.SwReloadMixin"));

        env = install();
        env.platform = "fabric";
        env.versions.put("superbwarfare", "1.20.1-0.8.9.1-2b217fd6fc");
        env.classes.add("com.atsuishio.superbwarfare.api.event.ShootEvent");
        assertEquals("t0889", SourceGate.tier(SourceGateRules.SUPERB_WARFARE));
        assertFalse(SourceGateMixins.shouldApply("com.atsuishio.superbwarfare.event.GunEventHandler",
                "com.flameforge.albionmastery.mixin.superbwarfare.SwReloadMixin"));
    }

    @Test
    void taczOnFabricNeedsUpstream120() {
        FakeEnvironment env = install();
        env.platform = "fabric";
        env.versions.put("tacz", "1.0.1-forge1.2.0-hotfix+mc1.20.1");
        assertTrue(SourceGate.isEnabled(SourceGateRules.TACZ));
        assertEquals("t120", SourceGate.tier(SourceGateRules.TACZ));
        assertTrue(SourceGateMixins.shouldApply("com.tacz.guns.client.resource.pojo.display.SoundData",
                "com.flameforge.albionmastery.mixin.tacz.GunSoundDataMixin"));

        // 跟 1.1.8 的旧移植线
        env = install();
        env.platform = "fabric";
        env.versions.put("tacz", "1.20.1-0.7.1-forge1.1.8-hotfix2");
        assertEquals(SourceStatus.Reason.OUT_OF_RANGE, SourceGate.status(SourceGateRules.TACZ).reason());
        assertFalse(SourceGateMixins.shouldApply("com.tacz.guns.resource.pojo.data.gun.GunData",
                "com.flameforge.albionmastery.mixin.tacz.GunFireRateMixin"));
    }

    @Test
    void everyRuleEvaluates() {
        install();
        for (SourceRule rule : SourceGate.rules()) {
            assertEquals(SourceStatus.State.ABSENT, SourceGate.status(rule.id()).state(), rule.id());
        }
    }
}
