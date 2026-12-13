package com.flameforge.albionmastery.mastery.spec;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecRules;
import com.flameforge.albionmastery.mastery.MasteryAdmin;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

// 迁移（存档特化版本低于 SPEC_DATA_VERSION 时做一次）：点数按现有等级现算，等级一点不丢；每个来源下正在用的特化按「原槽 1 在前、用的套数多的在前」排序，依次升到普通版满级，点数不够就升到能升的最高级。
// 原槽 1 的留在新槽 1；原槽 2 的：普通版满级且类型有突破点时自动突破、留在新槽 2（突破槽），否则挪到新槽 3，槽数配得太少放不下就卸下，等级照样保留；单件武器的独立配置同理。
// 改版前每个槽的键是「类型键」「类型键@2」，新版沿用，存档格式不用改，只是 @2 的含义变成了突破槽
public final class SpecMigration {

    private SpecMigration() {
    }

    public static void onLogin(ServerPlayer player) {
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return;
        }
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        // 读档后等级缓存全是 0，点数、满级武器数都靠它，先按当前曲线算一遍
        data.recomputeLevels(snapshot.weaponCurve(), snapshot.typeCurve(), snapshot.overallCurve());
        if (data.getSpecDataVersion() < MasteryData.SPEC_DATA_VERSION) {
            MinecraftServer server = player.getServer();
            boolean hadSpecs = migrate(data, snapshot, weaponKey -> server == null
                    ? data.getWeaponTypeKey(weaponKey) : MasteryAdmin.typeKeyOf(server, data, weaponKey, null));
            AmMod.LOGGER.info("玩家 {} 的特化存档已迁移到分级特化（原来有没有装特化：{}）",
                    player.getGameProfile().getName(), hadSpecs);
            if (hadSpecs) {
                player.sendSystemMessage(Component.translatable("msg.albionmastery.spec_migrated",
                                spareModPoints(data, snapshot), spareBreakthroughPoints(data, snapshot))
                        .withStyle(ChatFormatting.GOLD));
            }
        }
        for (String providerId : refundOverspent(data, snapshot, player.getGameProfile().getName())) {
            player.sendSystemMessage(Component.translatable("msg.albionmastery.spec_refunded",
                    SpecTerms.of(providerId, "page")).withStyle(ChatFormatting.YELLOW));
        }
    }

    // typeOf：1.0.0 存盘时会丢掉经验为 0 的武器记录，独立配置的类型要能从武器目录查
    public static boolean migrate(MasteryData data, MasteryConfig.Snapshot snapshot,
                                  Function<String, String> typeOf) {
        SpecRules rules = snapshot.specRules;
        // 配置键（类型键或武器键）-> 四个槽里的特化。1.0.0 只有前两个；
        // 退回 1.0.0 再升回来时（它不认新存档字段，会再迁移一遍），上次挪进槽 3 的也要算进来
        Map<String, Specialization[]> configs = new TreeMap<>(Comparator
                .comparing((String key) -> WeaponKeys.isValidWeaponKey(key) ? 1 : 0)
                .thenComparing(Comparator.naturalOrder()));
        for (Map.Entry<String, String> entry : data.getSpecializationsView().entrySet()) {
            int slot = WeaponKeys.specSlotOf(entry.getKey());
            Specialization spec = Specialization.byKey(entry.getValue());
            if (slot < 1 || slot > WeaponKeys.SPEC_SLOTS || spec == null || spec.isStandard()) {
                continue;
            }
            configs.computeIfAbsent(WeaponKeys.specBaseKey(entry.getKey()),
                    key -> new Specialization[WeaponKeys.SPEC_SLOTS])[slot - 1] = spec;
        }
        if (configs.isEmpty()) {
            data.setSpecDataVersion(MasteryData.SPEC_DATA_VERSION);
            return false;
        }

        // 和前面的槽同系（或就是同一个）的老组合本来就不生效，不给它分点
        Map<String, Map<Specialization, int[]>> usage = new LinkedHashMap<>();
        for (Specialization[] slots : configs.values()) {
            for (int i = 0; i < slots.length; i++) {
                Specialization spec = slots[i];
                if (spec == null || deadAt(slots, i)) {
                    continue;
                }
                int[] counts = usage.computeIfAbsent(spec.sourceId(), id -> new HashMap<>())
                        .computeIfAbsent(spec, key -> new int[2]);
                if (i == 0) {
                    counts[0]++;
                }
                counts[1]++;
            }
        }
        for (Map.Entry<String, Map<Specialization, int[]>> perSource : usage.entrySet()) {
            List<Map.Entry<Specialization, int[]>> ordered = new ArrayList<>(perSource.getValue().entrySet());
            ordered.sort(Comparator
                    .comparing((Map.Entry<Specialization, int[]> e) -> e.getValue()[0] > 0 ? 0 : 1)
                    .thenComparing(e -> -e.getValue()[1])
                    .thenComparing(e -> -e.getValue()[0])
                    .thenComparing(e -> e.getKey().ordinal()));
            int available = SpecPoints.modPointsAvailable(data, perSource.getKey(), snapshot);
            for (Map.Entry<Specialization, int[]> entry : ordered) {
                String key = entry.getKey().key();
                int level = data.getSpecLevel(key);
                while (level < rules.normalMax() && available >= rules.normalCost(level + 1)) {
                    available -= rules.normalCost(level + 1);
                    level++;
                }
                data.setSpecLevel(key, level);
            }
        }

        // 能突破就突破、留在突破槽，不能就挪到第二个普通槽；
        // 和槽 1 同系的老组合直接卸下（挪到哪都不生效，还会挡着同系的特化）
        for (Map.Entry<String, Specialization[]> entry : configs.entrySet()) {
            Specialization second = entry.getValue()[1];
            if (second == null) {
                continue;
            }
            String configKey = entry.getKey();
            boolean weapon = WeaponKeys.isValidWeaponKey(configKey);
            if (deadAt(entry.getValue(), 1)) {
                unequip(data, configKey, 2, weapon);
                continue;
            }
            String typeKey = weapon ? typeOf.apply(configKey) : configKey;
            if (rules.singleSlot()) {
                unequip(data, configKey, 2, weapon);
                continue;
            }
            if (typeKey != null && data.getSpecLevel(second.key()) >= rules.normalMax()) {
                int star = data.getBreakthrough(typeKey, second.key());
                int available = SpecPoints.breakthroughPointsAvailable(data, typeKey, snapshot);
                while (star < rules.breakthroughMax() && available >= rules.breakthroughCost(star + 1)) {
                    available -= rules.breakthroughCost(star + 1);
                    star++;
                }
                data.setBreakthrough(typeKey, second.key(), star);
                if (star > 0) {
                    // 键还是「@2」，新版里就是突破槽，不用动
                    continue;
                }
            }
            data.setSpecialization(configKey, 2, null);
            if (rules.slotCount >= 3 && data.getSpecialization(configKey, 3) == null) {
                data.setSpecialization(configKey, 3, second.key());
            } else {
                unequip(data, configKey, 2, weapon);
            }
        }
        data.setSpecDataVersion(MasteryData.SPEC_DATA_VERSION);
        return true;
    }

    private static boolean deadAt(Specialization[] slots, int index) {
        Specialization spec = slots[index];
        if (spec == null) {
            return false;
        }
        for (int i = 0; i < index; i++) {
            if (slots[i] != null && (slots[i] == spec || spec.conflictsWith(slots[i]))) {
                return true;
            }
        }
        return false;
    }

    // 武器的独立配置要写成制式：全删光的话独立配置就认不出来了，武器会突然改跟类型的配置
    private static void unequip(MasteryData data, String configKey, int slot, boolean weapon) {
        Specialization standard = weapon ? Specialization.standardOf(WeaponKeys.providerOf(configKey)) : null;
        data.setSpecialization(configKey, slot, standard == null ? null : standard.key());
    }

    // 退之前把旧等级写进日志：配置写错、经验曲线改了都会触发，管理员能照着 spec level 补回去
    public static Set<String> refundOverspent(MasteryData data, MasteryConfig.Snapshot snapshot, String player) {
        SpecRules rules = snapshot.specRules;
        Set<String> refunded = new LinkedHashSet<>();
        Set<String> sources = new LinkedHashSet<>();
        for (String specKey : data.getSpecLevelsView().keySet()) {
            Specialization spec = Specialization.byKey(specKey);
            if (spec != null) {
                sources.add(spec.sourceId());
            }
        }
        for (String providerId : sources) {
            if (SpecPoints.modPointsAvailable(data, providerId, snapshot) < 0) {
                AmMod.LOGGER.warn("玩家 {} 在来源 {} 花的改装点超过现有点数，整份退回；退回前的等级 {}，突破 {}",
                        player, providerId, levelsOf(data, providerId), breakthroughsOf(data, providerId, null));
                data.clearSourceProgress(providerId);
                SpecializationManager.pruneUnusable(data, rules, providerId, null);
                refunded.add(providerId);
            }
        }
        for (String typeKey : new ArrayList<>(data.getBreakthroughsView().keySet())) {
            if (SpecPoints.breakthroughPointsAvailable(data, typeKey, snapshot) < 0) {
                AmMod.LOGGER.warn("玩家 {} 在类型 {} 花的突破点超过现有点数，整份退回；退回前的突破 {}",
                        player, typeKey, breakthroughsOf(data, null, typeKey));
                data.clearTypeBreakthroughs(typeKey);
                String providerId = WeaponKeys.providerOf(typeKey);
                SpecializationManager.pruneUnusable(data, rules, providerId, typeKey);
                if (providerId != null) {
                    refunded.add(providerId);
                }
            }
        }
        return refunded;
    }

    private static Map<String, Integer> levelsOf(MasteryData data, String providerId) {
        Map<String, Integer> levels = new TreeMap<>();
        data.getSpecLevelsView().forEach((key, level) -> {
            Specialization spec = Specialization.byKey(key);
            if (spec != null && spec.sourceId().equals(providerId)) {
                levels.put(key, level);
            }
        });
        return levels;
    }

    private static Map<String, Map<String, Integer>> breakthroughsOf(MasteryData data, @Nullable String providerId,
                                                                     @Nullable String typeKey) {
        Map<String, Map<String, Integer>> result = new TreeMap<>();
        data.getBreakthroughsView().forEach((type, perType) -> {
            if ((typeKey == null || typeKey.equals(type))
                    && (providerId == null || providerId.equals(WeaponKeys.providerOf(type)))) {
                result.put(type, new TreeMap<>(perType));
            }
        });
        return result;
    }

    private static int spareModPoints(MasteryData data, MasteryConfig.Snapshot snapshot) {
        int spare = 0;
        for (String overallKey : data.getOverallsView().keySet()) {
            spare += Math.max(0, SpecPoints.modPointsAvailable(data, WeaponKeys.providerOf(overallKey), snapshot));
        }
        return spare;
    }

    private static int spareBreakthroughPoints(MasteryData data, MasteryConfig.Snapshot snapshot) {
        int spare = 0;
        for (String typeKey : data.getTypesView().keySet()) {
            spare += Math.max(0, SpecPoints.breakthroughPointsAvailable(data, typeKey, snapshot));
        }
        return spare;
    }
}
