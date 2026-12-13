package com.flameforge.albionmastery.mastery.armor;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecRules;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.Specialization;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.compat.ArmorSupport;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// 穿着的几件里同系的只算一个（突破过的优先，再比等级），全身最多四个系各一个，和一件武器的四个槽一样多
public final class ArmorSpecs {

    private static final Map<UUID, Cached> SERVER_CACHE = new ConcurrentHashMap<>();

    private record Cached(long tick, SpecializationValues values) {
    }

    private record Pick(Specialization spec, boolean breakthrough, int level, double scale) {
    }

    private ArmorSpecs() {
    }

    /** 服务端每 tick 每人只算一次。 */
    public static SpecializationValues values(Player player) {
        if (player.level().isClientSide()) {
            return compute(player);
        }
        long tick = player.level().getGameTime();
        Cached cached = SERVER_CACHE.get(player.getUUID());
        if (cached != null && cached.tick() == tick) {
            return cached.values();
        }
        SpecializationValues values = compute(player);
        SERVER_CACHE.put(player.getUUID(), new Cached(tick, values));
        return values;
    }

    public static void forget(UUID player) {
        SERVER_CACHE.remove(player);
    }

    public static void clear() {
        SERVER_CACHE.clear();
    }

    private static SpecializationValues compute(Player player) {
        MasteryData data = SpecializationEffects.dataFor(player);
        MasteryConfig.Snapshot snapshot = SpecializationEffects.snapshotFor(player);
        if (data == null || !snapshot.enableSpecialization) {
            return SpecializationValues.NEUTRAL;
        }
        SpecRules rules = snapshot.specRules;
        Map<String, Pick> byFamily = new LinkedHashMap<>();
        for (EquipmentSlot slot : ArmorSupport.SLOTS) {
            ResolvedWeapon piece = ArmorSupport.worn(player.getItemBySlot(slot), slot);
            if (piece == null) {
                continue;
            }
            for (int index = 1; index <= rules.slotCount; index++) {
                Specialization spec = SpecializationEffects.activeSpec(data, piece.typeKey(), piece.weaponKey(),
                        index, snapshot);
                if (spec == null) {
                    continue;
                }
                boolean breakthrough = SpecializationEffects.usesBreakthrough(data, piece.typeKey(), spec, index, rules);
                int level = breakthrough ? data.getBreakthrough(piece.typeKey(), spec.key()) : data.getSpecLevel(spec.key());
                if (level <= 0) {
                    continue;
                }
                double scale = breakthrough ? rules.breakthroughScale(level) : rules.normalScale(level);
                Pick old = byFamily.get(spec.family());
                if (old == null || scale > old.scale()) {
                    byFamily.put(spec.family(), new Pick(spec, breakthrough, level, scale));
                }
            }
        }
        SpecializationValues result = null;
        for (Pick pick : byFamily.values()) {
            SpecializationValues values = snapshot.specValues(pick.spec(), pick.breakthrough(), pick.level());
            result = result == null ? values : SpecializationValues.combine(result, values);
        }
        return result == null ? SpecializationValues.NEUTRAL : result;
    }

    public static boolean fullSetOfOneMod(Player player) {
        String namespace = null;
        for (EquipmentSlot slot : ArmorSupport.SLOTS) {
            ResolvedWeapon piece = ArmorSupport.worn(player.getItemBySlot(slot), slot);
            if (piece == null) {
                return false;
            }
            String ns = piece.weaponId().getNamespace();
            if (namespace == null) {
                namespace = ns;
            } else if (!namespace.equals(ns)) {
                return false;
            }
        }
        return true;
    }

    public static double bonusRatio(Player player, @Nullable MasteryData data, MasteryConfig.Snapshot snapshot,
                                    ResolvedWeapon piece, SpecializationValues body) {
        if (data == null) {
            return 0.0D;
        }
        double ratio = MasteryHelper.computeBonus(data, piece, snapshot).total();
        if (ratio <= 0.0D) {
            return 0.0D;
        }
        ratio *= body.armorBase();
        if (body.resonance() != 1.0D && fullSetOfOneMod(player)) {
            ratio *= body.resonance();
        }
        return Math.max(0.0D, ratio);
    }
}
