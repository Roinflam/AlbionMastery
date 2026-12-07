package com.flameforge.albionmastery.config;

import com.flameforge.albionmastery.item.TomeTier;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LevelCapTest {

    private static MasteryConfig.Snapshot snapshot(boolean enabled, int... stages) {
        return new MasteryConfig.Snapshot(100, 0.005D, 0.01D, 0.02D, 0.001D, 100.0D,
                Map.of(),
                80.0D, 1.0D, 3.0D, 10.0D, 1.5D, 2.0D, 2.0D,
                true, true, 3600, SpecRules.createDefault(), Map.of(), true, List.of(), List.of(),
                0.3D, 0.3D, 0.5D, 100, Map.of(), Map.of(), enabled, stages, new long[]{500L, 600L});
    }

    private static ResolvedWeapon sword() {
        String provider = WeaponKeys.PROVIDER_VANILLA_MELEE;
        return ResolvedWeapon.ofKeys(
                WeaponKeys.weaponKey(provider, ResourceLocation.fromNamespaceAndPath("minecraft", "iron_sword")),
                WeaponKeys.typeKey(provider, "sword"));
    }

    @Test
    void stagesParse() {
        assertArrayEquals(new int[]{20, 40, 60}, MasteryConfig.parseLevelCapStages("40, 20，60,abc,20,0"));
        assertArrayEquals(new int[0], MasteryConfig.parseLevelCapStages(" "));
    }

    @Test
    void capFollowsStage() {
        MasteryConfig.Snapshot on = snapshot(true, 20, 40);
        assertEquals(20, on.levelCap(0));
        assertEquals(40, on.levelCap(1));
        assertEquals(100, on.levelCap(2));
        assertEquals(100, on.levelCap(9));
        // 阶段写得比等级上限还高时以等级上限为准
        assertEquals(100, snapshot(true, 500).levelCap(0));
        assertEquals(100, snapshot(false, 20, 40).levelCap(0));
    }

    @Test
    void xpStopsAtCapUntilUnlocked() {
        MasteryConfig.Snapshot on = snapshot(true, 20, 40);
        ResolvedWeapon weapon = sword();
        MasteryData data = new MasteryData();

        MasteryHelper.awardXp(data, weapon, 100_000_000L, on, false);
        assertEquals(20, data.getWeaponLevel(weapon.weaponKey()));
        assertEquals(20, data.getTypeLevel(weapon.typeKey()));
        assertEquals(20, data.getOverallLevel(weapon.overallKey()));
        assertEquals(on.weaponCurve().totalXpToReach(20), data.getWeaponXp(weapon.weaponKey()));
        assertFalse(MasteryHelper.awardXp(data, weapon, 1000L, on, false));

        data.setCapStage(1);
        assertTrue(MasteryHelper.awardXp(data, weapon, 100_000_000L, on, false));
        assertEquals(40, data.getWeaponLevel(weapon.weaponKey()));

        data.setCapStage(2);
        MasteryHelper.awardXp(data, weapon, 100_000_000L, on, false);
        assertEquals(100, data.getWeaponLevel(weapon.weaponKey()));
    }

    @Test
    void capOffLeavesXpAlone() {
        MasteryConfig.Snapshot off = snapshot(false, 20, 40);
        ResolvedWeapon weapon = sword();
        MasteryData data = new MasteryData();
        MasteryHelper.awardXp(data, weapon, 100_000_000L, off, false);
        assertEquals(100, data.getWeaponLevel(weapon.weaponKey()));
    }

    @Test
    void stageSurvivesSaveAndCopy() {
        MasteryData data = new MasteryData();
        data.setCapStage(3);
        CompoundTag tag = data.serializeNBT();
        MasteryData loaded = new MasteryData();
        loaded.deserializeNBT(tag);
        assertEquals(3, loaded.getCapStage());
        MasteryData copy = new MasteryData();
        copy.copyFrom(loaded);
        assertEquals(3, copy.getCapStage());
        assertEquals(0, new MasteryData().serializeNBT().getInt("CapStage"));
    }

    @Test
    void tomeLootMatchesTiersAndWildcards() {
        TomeLoot loot = TomeLoot.parse(List.of(
                "minecraft:chests/ancient_city=master=0.04",
                "minecraft:chests/ancient_city=elder=0.004",
                "dungeons_arise:chests/*_treasure=expert=0.03",
                "dungeons_arise:chests/foundry/foundry_treasure=expert=0.5",
                "bad line", "minecraft:chests/x=nosuch=0.1", "minecraft:chests/x=adept=0"));
        Map<TomeTier, Float> city = loot.chancesFor(ResourceLocation.parse("minecraft:chests/ancient_city"));
        assertEquals(2, city.size());
        assertEquals(0.004F, city.get(TomeTier.ELDER));
        assertEquals(0.5F, loot.chancesFor(ResourceLocation.parse("dungeons_arise:chests/foundry/foundry_treasure"))
                .get(TomeTier.EXPERT));
        assertEquals(0.03F, loot.chancesFor(ResourceLocation.parse("dungeons_arise:chests/aviary/aviary_treasure"))
                .get(TomeTier.EXPERT));
        assertTrue(loot.chancesFor(ResourceLocation.parse("dungeons_arise:chests/aviary/aviary_normal")).isEmpty());
        assertTrue(loot.chancesFor(ResourceLocation.parse("minecraft:chests/x")).isEmpty());
    }

    @Test
    void snapshotRoundTrip() {
        MasteryConfig.Snapshot on = snapshot(true, 20, 40);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        on.write(buf);
        MasteryConfig.Snapshot read = MasteryConfig.Snapshot.read(buf);
        assertEquals(0, buf.readableBytes());
        assertTrue(read.levelCapEnabled);
        assertEquals(2, read.levelCapStageCount());
        assertEquals(40, read.levelCap(1));
        assertEquals(500L, read.tomeXp(TomeTier.ADEPT));
        assertEquals(600L, read.tomeXp(TomeTier.EXPERT));
        assertEquals(TomeTier.ELDER.defaultXp(), read.tomeXp(TomeTier.ELDER));
    }
}
