package com.flameforge.albionmastery.compat.simplyswords;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.mastery.LevelCurve;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.rank.MasteryRank;
import com.flameforge.albionmastery.mastery.spec.SpecPoints;
import com.flameforge.albionmastery.mastery.spec.Specialization;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimplySwordsMigrationTest {

    private static final String VM = WeaponKeys.PROVIDER_VANILLA_MELEE;
    private static final String SS = WeaponKeys.PROVIDER_SIMPLY_SWORDS;
    private static final String SWORD = WeaponKeys.typeKey(VM, "sword");
    private static final String AXE = WeaponKeys.typeKey(VM, "axe");

    private static final String TEMPERED = Specialization.SWORD_TEMPERED_EDGE.key();
    private static final String SERRATED = Specialization.SWORD_SERRATED.key();

    // 测试里没有物品注册表：命名空间 simplyswords 的都当成它的剑，类型照它的名字规则
    private static final Function<ResourceLocation, String> TYPE_OF = id ->
            "simplyswords".equals(id.getNamespace()) ? SimplySwordsKinds.kindOfOwnSword(id.getPath()) : null;

    private final MasteryConfig.Snapshot snapshot = MasteryConfig.Snapshot.createDefault();
    private final List<String> report = new ArrayList<>();

    private static String vm(String id) {
        return WeaponKeys.weaponKey(VM, ResourceLocation.tryParse(id));
    }

    private static String ss(String id) {
        return WeaponKeys.weaponKey(SS, ResourceLocation.tryParse(id));
    }

    private long weaponMax() {
        LevelCurve curve = snapshot.weaponCurve();
        return curve.totalXpToReach(curve.getMaxLevel());
    }

    private long typeXpFor(int level) {
        return snapshot.typeCurve().totalXpToReach(level);
    }

    private long overallXpFor(int level) {
        return snapshot.overallCurve().totalXpToReach(level);
    }

    private static CompoundTag entry(String key, long xp, String typeKey) {
        CompoundTag tag = new CompoundTag();
        tag.putString("K", key);
        tag.putLong("X", xp);
        if (typeKey != null) {
            tag.putString("T", typeKey);
        }
        return tag;
    }

    private static CompoundTag spec(String slotKey, String specKey) {
        CompoundTag tag = new CompoundTag();
        tag.putString("S", slotKey);
        tag.putString("V", specKey);
        return tag;
    }

    private static CompoundTag level(String specKey, int level) {
        CompoundTag tag = new CompoundTag();
        tag.putString("S", specKey);
        tag.putInt("L", level);
        return tag;
    }

    private static CompoundTag star(String typeKey, String specKey, int star) {
        CompoundTag tag = level(specKey, star);
        tag.putString("T", typeKey);
        return tag;
    }

    /**
     * 样例存档：剑类里三件满级简易刀剑武器 + 一件满级铁剑，类型 30 级，突破点 3 + 4 = 7 全部花掉；
     * 斧类一件满级巨斧；细剑两边都有记录；武士刀上配了独立特化；另有一件别的模组的武士刀不该被搬。
     */
    private MasteryData sample() {
        long max = weaponMax();
        CompoundTag root = new CompoundTag();
        ListTag weapons = new ListTag();
        weapons.add(entry(vm("simplyswords:iron_katana"), max, SWORD));
        weapons.add(entry(vm("simplyswords:iron_longsword"), max, SWORD));
        weapons.add(entry(vm("simplyswords:watcher_claymore"), max, SWORD));
        weapons.add(entry(vm("simplyswords:iron_greataxe"), max, AXE));
        weapons.add(entry(vm("simplyswords:iron_rapier"), max / 3, SWORD));
        weapons.add(entry(ss("simplyswords:iron_rapier"), max / 2, WeaponKeys.typeKey(SS, "rapier")));
        weapons.add(entry(vm("minecraft:iron_sword"), max, SWORD));
        weapons.add(entry(vm("minecraft:diamond_axe"), max / 4, AXE));
        weapons.add(entry(vm("othermod:fancy_katana"), max / 5, SWORD));
        root.put("Weapons", weapons);

        ListTag types = new ListTag();
        types.add(entry(SWORD, typeXpFor(30), null));
        types.add(entry(AXE, typeXpFor(5), null));
        types.add(entry(WeaponKeys.typeKey(SS, "rapier"), typeXpFor(2), null));
        root.put("Types", types);
        ListTag overalls = new ListTag();
        overalls.add(entry(WeaponKeys.overallKey(VM), overallXpFor(60), null));
        overalls.add(entry(WeaponKeys.overallKey(SS), overallXpFor(3), null));
        root.put("Overalls", overalls);

        ListTag specs = new ListTag();
        specs.add(spec(WeaponKeys.specSlotKey(SWORD, 1), TEMPERED));
        specs.add(spec(WeaponKeys.specSlotKey(SWORD, 2), SERRATED));
        specs.add(spec(WeaponKeys.specSlotKey(vm("simplyswords:iron_katana"), 1), SERRATED));
        specs.add(spec(WeaponKeys.specSlotKey(vm("simplyswords:iron_katana"), 2), TEMPERED));
        specs.add(spec(WeaponKeys.specSlotKey(vm("minecraft:iron_sword"), 1), TEMPERED));
        root.put("Specs", specs);
        ListTag levels = new ListTag();
        levels.add(level(TEMPERED, 4));
        levels.add(level(SERRATED, 4));
        root.put("SpecLv", levels);
        ListTag stars = new ListTag();
        stars.add(star(SWORD, TEMPERED, 5));
        stars.add(star(SWORD, SERRATED, 2));
        root.put("SpecBt", stars);
        root.putInt("SpecVer", MasteryData.SPEC_DATA_VERSION);

        MasteryData data = new MasteryData();
        data.deserializeNBT(root);
        data.recomputeLevels(snapshot.weaponCurve(), snapshot.typeCurve(), snapshot.overallCurve());
        return data;
    }

    private double multiplier(MasteryData data, String weaponKey, String typeKey) {
        ResolvedWeapon weapon = ResolvedWeapon.ofKeys(weaponKey, typeKey);
        assertNotNull(weapon);
        return MasteryHelper.computeBonus(data, weapon, snapshot).multiplier();
    }

    private void line(String format, Object... args) {
        report.add(String.format(java.util.Locale.ROOT, format, args));
    }

    @Test
    void migratesSampleAndIsIdempotent() throws IOException {
        long max = weaponMax();
        MasteryData data = sample();

        int rankBefore = SpecializationEffects.rankOf(data, snapshot);
        long levelsBefore = data.getTotalWeaponLevels();
        int swordPointsBefore = SpecPoints.breakthroughPointsTotal(data, SWORD, snapshot);
        int swordSpentBefore = SpecPoints.breakthroughPointsSpent(data, SWORD, snapshot.specRules);
        double ironSwordBefore = multiplier(data, vm("minecraft:iron_sword"), SWORD);
        double katanaBefore = multiplier(data, vm("simplyswords:iron_katana"), SWORD);
        int vmModBefore = SpecPoints.modPointsAvailable(data, VM, snapshot);
        assertEquals(4, data.getMaxedWeaponCount(SWORD));
        assertEquals(7, swordPointsBefore);
        assertEquals(7, swordSpentBefore);

        SimplySwordsMigration.Result first = SimplySwordsMigration.migrate(data, snapshot, TYPE_OF, "sample");
        CompoundTag afterFirst = data.serializeNBT();

        // 单件
        assertEquals(5, first.moves().size());
        for (String id : List.of("iron_katana", "iron_longsword", "watcher_claymore", "iron_greataxe", "iron_rapier")) {
            assertEquals(0L, data.getWeaponXp(vm("simplyswords:" + id)), id);
        }
        assertEquals(max, data.getWeaponXp(ss("simplyswords:iron_katana")));
        assertEquals(WeaponKeys.typeKey(SS, "katana"), data.getWeaponTypeKey(ss("simplyswords:iron_katana")));
        assertEquals(WeaponKeys.typeKey(SS, "longsword"), data.getWeaponTypeKey(ss("simplyswords:iron_longsword")));
        assertEquals(WeaponKeys.typeKey(SS, "claymore"), data.getWeaponTypeKey(ss("simplyswords:watcher_claymore")));
        assertEquals(WeaponKeys.typeKey(SS, "greataxe"), data.getWeaponTypeKey(ss("simplyswords:iron_greataxe")));
        assertEquals(max / 3 + max / 2, data.getWeaponXp(ss("simplyswords:iron_rapier")));
        assertEquals(max, data.getWeaponXp(vm("minecraft:iron_sword")));
        assertEquals(max / 5, data.getWeaponXp(vm("othermod:fancy_katana")));
        assertEquals(max / 4, data.getWeaponXp(vm("minecraft:diamond_axe")));

        // 类型层、来源层：新来源加上搬来的，原版近战不扣
        assertEquals(typeXpFor(30), data.getTypeXp(SWORD));
        assertEquals(typeXpFor(5), data.getTypeXp(AXE));
        assertEquals(typeXpFor(2) + max / 3, data.getTypeXp(WeaponKeys.typeKey(SS, "rapier")));
        assertEquals(Math.min(max, typeCap()), data.getTypeXp(WeaponKeys.typeKey(SS, "katana")));
        assertEquals(overallXpFor(60), data.getOverallXp(WeaponKeys.overallKey(VM)));
        long movedXp = 4 * max + max / 3;
        assertEquals(Math.min(overallCap(), overallXpFor(3) + movedXp), data.getOverallXp(WeaponKeys.overallKey(SS)));

        // 突破：剑类满级单件 4 → 1，点数 7 → 4，花超，整份退回；斧类没花，不动
        assertEquals(1, data.getMaxedWeaponCount(SWORD));
        assertEquals(List.of(SWORD), first.refundedTypes());
        assertEquals(0, data.getBreakthrough(SWORD, TEMPERED));
        assertEquals(0, data.getBreakthrough(SWORD, SERRATED));
        assertTrue(SpecPoints.breakthroughPointsAvailable(data, SWORD, snapshot) >= 0);
        // 突破槽里的特化突破没了，卸下；槽 1 的普通版还有等级，留着
        assertEquals(TEMPERED, data.getSpecialization(SWORD, 1));
        assertNull(data.getSpecialization(SWORD, 2));

        // 特化：武士刀的独立配置取消，铁剑的留着；特化等级（改装点）不动
        assertEquals(java.util.Set.of(vm("simplyswords:iron_katana")), first.clearedOverrides());
        assertFalse(data.hasWeaponOverride(vm("simplyswords:iron_katana")));
        assertFalse(data.hasWeaponOverride(ss("simplyswords:iron_katana")));
        assertTrue(data.hasWeaponOverride(vm("minecraft:iron_sword")));
        assertEquals(4, data.getSpecLevel(TEMPERED));
        assertEquals(4, data.getSpecLevel(SERRATED));
        assertTrue(first.needsNotice());
        assertNotNull(SimplySwordsMigration.notice(first));

        int rankAfter = SpecializationEffects.rankOf(data, snapshot);
        long levelsAfter = data.getTotalWeaponLevels();
        assertTrue(levelsAfter <= levelsBefore);
        assertTrue(rankAfter <= rankBefore);
        double ironSwordAfter = multiplier(data, vm("minecraft:iron_sword"), SWORD);
        double katanaAfter = multiplier(data, ss("simplyswords:iron_katana"), WeaponKeys.typeKey(SS, "katana"));
        assertTrue(ironSwordAfter < ironSwordBefore);
        int vmModAfter = SpecPoints.modPointsAvailable(data, VM, snapshot);

        // 再跑一遍：什么都不变
        SimplySwordsMigration.Result second = SimplySwordsMigration.migrate(data, snapshot, TYPE_OF, "sample");
        assertFalse(second.changed());
        assertFalse(second.needsNotice());
        assertEquals(afterFirst, data.serializeNBT());

        // 再从同一份存档重新读一次跑两遍，结果和第一次一样
        MasteryData again = sample();
        SimplySwordsMigration.migrate(again, snapshot, TYPE_OF, "sample");
        SimplySwordsMigration.migrate(again, snapshot, TYPE_OF, "sample");
        assertEquals(afterFirst, again.serializeNBT());

        line("样例存档：剑类 3 件满级简易刀剑 + 1 件满级铁剑，类型 30 级；斧类 1 件满级巨斧；细剑两边都有记录；武士刀配了独立特化");
        line("| 项 | 迁移前 | 迁移后 |");
        line("|---|---|---|");
        line("| 搬走的单件 | - | %d 件 |", first.moves().size());
        line("| 剑类满级单件数 | 4 | %d |", data.getMaxedWeaponCount(SWORD));
        line("| 剑类突破点（有 / 花） | %d / %d | %d / %d |", swordPointsBefore, swordSpentBefore,
                SpecPoints.breakthroughPointsTotal(data, SWORD, snapshot),
                SpecPoints.breakthroughPointsSpent(data, SWORD, snapshot.specRules));
        line("| 退回突破的类型 | - | %s |", first.refundedTypes());
        line("| 剑类槽 1 / 槽 2 | %s / %s | %s / %s |", TEMPERED, SERRATED,
                data.getSpecialization(SWORD, 1), data.getSpecialization(SWORD, 2));
        line("| 取消的独立特化 | - | %s |", first.clearedOverrides());
        line("| 原版近战改装点剩余 | %d | %d |", vmModBefore, vmModAfter);
        line("| 武器等级总和 | %d | %d |", levelsBefore, levelsAfter);
        line("| 段位 | %d | %d |", rankBefore, rankAfter);
        line("| 铁剑倍率 | %.4f | %.4f |", ironSwordBefore, ironSwordAfter);
        line("| 武士刀倍率（迁前原版近战 / 迁后简易刀剑） | %.4f | %.4f |", katanaBefore, katanaAfter);
        line("| 细剑经验（原版近战 + 新来源 → 合并） | %d + %d | %d |", max / 3, max / 2,
                data.getWeaponXp(ss("simplyswords:iron_rapier")));
        line("| 第二遍 changed / 存档逐字节相同 | - | %s / %s |", second.changed(), afterFirst.equals(data.serializeNBT()));
        writeReport("migration");
    }

    @Test
    void accumulatesRecordsAddedWhileSourceWasDisabled() throws IOException {
        long max = weaponMax();
        MasteryData data = sample();
        SimplySwordsMigration.migrate(data, snapshot, TYPE_OF, "sample");
        long overall = data.getOverallXp(WeaponKeys.overallKey(SS));
        long spearType = data.getTypeXp(WeaponKeys.typeKey(SS, "spear"));

        // 来源关掉的那段时间，新练的记回原版近战
        data.addWeaponXp(vm("simplyswords:iron_spear"), SWORD, 500L, snapshot.weaponCurve());
        data.addWeaponXp(vm("simplyswords:iron_katana"), SWORD, 200L, snapshot.weaponCurve());
        SimplySwordsMigration.Result result = SimplySwordsMigration.migrate(data, snapshot, TYPE_OF, "sample");

        assertEquals(2, result.moves().size());
        assertEquals(500L, data.getWeaponXp(ss("simplyswords:iron_spear")));
        assertEquals(max, data.getWeaponXp(ss("simplyswords:iron_katana")));
        assertEquals(spearType + 500L, data.getTypeXp(WeaponKeys.typeKey(SS, "spear")));
        assertEquals(Math.min(overallCap(), overall + 700L), data.getOverallXp(WeaponKeys.overallKey(SS)));
        assertEquals(0L, data.getWeaponXp(vm("simplyswords:iron_spear")));
        assertFalse(SimplySwordsMigration.migrate(data, snapshot, TYPE_OF, "sample").changed());

        line("累加：迁移后又在原版近战下记了长矛 500、武士刀 200（武士刀新键已满）");
        line("| 项 | 结果 |");
        line("|---|---|");
        line("| 第二次搬走 | %d 件 |", result.moves().size());
        line("| 长矛新键经验 | %d |", data.getWeaponXp(ss("simplyswords:iron_spear")));
        line("| 武士刀新键经验（封顶） | %d / 上限 %d |", data.getWeaponXp(ss("simplyswords:iron_katana")), max);
        line("| 新来源来源层 | %d → %d |", overall, data.getOverallXp(WeaponKeys.overallKey(SS)));
        writeReport("accumulate");
    }

    @Test
    void noRecordsMeansNoChange() {
        MasteryData data = new MasteryData();
        data.addWeaponXp(vm("minecraft:iron_sword"), SWORD, 100L, snapshot.weaponCurve());
        CompoundTag before = data.serializeNBT();
        assertFalse(SimplySwordsMigration.migrate(data, snapshot, TYPE_OF, "empty").changed());
        assertEquals(before, data.serializeNBT());
    }

    @Test
    void keepsOverCapXpAndClearsOverridesWithoutRecord() {
        long max = weaponMax();
        CompoundTag root = new CompoundTag();
        ListTag weapons = new ListTag();
        // 服务端调低过上限：旧记录比现在的单件上限高，新键上还没有记录
        weapons.add(entry(vm("simplyswords:iron_katana"), max * 2, SWORD));
        root.put("Weapons", weapons);
        ListTag specs = new ListTag();
        // 长矛只剩独立特化、没有经验记录
        specs.add(spec(WeaponKeys.specSlotKey(vm("simplyswords:iron_spear"), 1), TEMPERED));
        specs.add(spec(WeaponKeys.specSlotKey(vm("minecraft:iron_sword"), 1), TEMPERED));
        root.put("Specs", specs);
        root.putInt("SpecVer", MasteryData.SPEC_DATA_VERSION);
        MasteryData data = new MasteryData();
        data.deserializeNBT(root);

        SimplySwordsMigration.Result result = SimplySwordsMigration.migrate(data, snapshot, TYPE_OF, "cap");
        assertEquals(max * 2, data.getWeaponXp(ss("simplyswords:iron_katana")));
        assertEquals(java.util.Set.of(vm("simplyswords:iron_spear")), result.clearedOverrides());
        assertFalse(data.hasWeaponOverride(vm("simplyswords:iron_spear")));
        assertTrue(data.hasWeaponOverride(vm("minecraft:iron_sword")));
        assertTrue(result.refundedSources().isEmpty());

        SimplySwordsMigration.Result again = SimplySwordsMigration.migrate(data, snapshot, TYPE_OF, "cap");
        assertFalse(again.changed());
        assertFalse(again.needsNotice());
    }

    @Test
    void refundsOtherSourceWhenMergeDropsRank() {
        long max = weaponMax();
        int maxLevel = snapshot.weaponCurve().getMaxLevel();
        int half = snapshot.weaponCurve().levelFor(max / 2);
        // 找一个满级武器数，让「细剑两条各半」合并后等级之和刚好掉过一档段位改装点
        int fillers = -1;
        for (int k = 0; k < 400 && fillers < 0; k++) {
            if (rankPoints((long) k * maxLevel + 2L * half) > rankPoints((long) k * maxLevel + maxLevel)) {
                fillers = k;
            }
        }
        assertTrue(fillers >= 0, "找不到跨档的样例");

        CompoundTag root = new CompoundTag();
        ListTag weapons = new ListTag();
        for (int i = 0; i < fillers; i++) {
            weapons.add(entry(vm("minecraft:filler_" + i), max, SWORD));
        }
        weapons.add(entry(vm("simplyswords:iron_rapier"), max / 2, SWORD));
        weapons.add(entry(ss("simplyswords:iron_rapier"), max / 2, WeaponKeys.typeKey(SS, "rapier")));
        root.put("Weapons", weapons);
        root.putInt("SpecVer", MasteryData.SPEC_DATA_VERSION);
        MasteryData data = new MasteryData();
        data.deserializeNBT(root);
        data.recomputeLevels(snapshot.weaponCurve(), snapshot.typeCurve(), snapshot.overallCurve());

        // 枪械来源把段位给的改装点全部花掉
        String tacz = WeaponKeys.PROVIDER_TACZ_GUN;
        int budget = SpecPoints.modPointsTotal(data, tacz, snapshot);
        assertTrue(budget > 0);
        for (Specialization spec : Specialization.forSource(tacz)) {
            if (budget <= 0) {
                break;
            }
            if (spec.isStandard()) {
                continue;
            }
            int level = 0;
            while (level < 5 && snapshot.specRules.normalSpent(level + 1) <= budget) {
                level++;
            }
            budget -= snapshot.specRules.normalSpent(level);
            data.setSpecLevel(spec.key(), level);
        }
        assertEquals(0, SpecPoints.modPointsAvailable(data, tacz, snapshot));

        SimplySwordsMigration.Result result = SimplySwordsMigration.migrate(data, snapshot, TYPE_OF, "rank");
        assertEquals(List.of(tacz), result.refundedSources());
        assertTrue(result.needsNotice());
        assertTrue(SpecPoints.modPointsAvailable(data, tacz, snapshot) >= 0);
        for (Specialization spec : Specialization.forSource(tacz)) {
            assertEquals(0, data.getSpecLevel(spec.key()), spec.key());
        }
        assertNotNull(SimplySwordsMigration.sourcesNotice(result));
    }

    private int rankPoints(long levelSum) {
        return snapshot.specRules.modPointsFromRank(MasteryRank.rankFor(
                MasteryRank.rankXpForLevelSum(levelSum, snapshot.rankXpPerWeaponLevel)));
    }

    @Test
    void kindsFollowItsOwnNamingRules() {
        Map<String, String> expected = Map.of(
                "iron_katana", "katana", "netherite_greathammer", "greathammer", "diamond_hammer", "hammer",
                "gold_twinblade", "twinblade", "watcher_claymore", "claymore", "stormbringer", "longsword",
                "sword_on_a_stick", "spear", "brimstone_sai", "sai", "runic_tablet_sword", "other");
        expected.forEach((path, kind) -> assertEquals(kind, SimplySwordsKinds.kindOfOwnSword(path), path));
    }

    private long typeCap() {
        return snapshot.typeCurve().totalXpToReach(snapshot.typeCurve().getMaxLevel());
    }

    private long overallCap() {
        return snapshot.overallCurve().totalXpToReach(snapshot.overallCurve().getMaxLevel());
    }

    private void writeReport(String name) throws IOException {
        Path out = Path.of("build", "n2-" + name + "-check.md");
        Files.createDirectories(out.getParent());
        Files.write(out, report, StandardCharsets.UTF_8);
    }
}
