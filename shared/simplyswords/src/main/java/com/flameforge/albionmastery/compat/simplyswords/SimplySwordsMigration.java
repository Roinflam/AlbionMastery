package com.flameforge.albionmastery.compat.simplyswords;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.SpecPoints;
import com.flameforge.albionmastery.mastery.spec.SpecializationManager;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * 简易刀剑改成独立来源以前，它的武器记在原版近战下面（{@code vanilla_melee/simplyswords:xxx}，类型是剑、斧、其它）。
 * 登录时把这些记录搬到新来源，不然看上去像进度没了。
 *
 * <p>不用版本标记，每次登录都跑：判据是「原版近战下还有能被本来源认走的单件记录」，搬一条删一条，
 * 搬完再跑什么都不做；来源被关掉的那段时间里又记回原版近战的，下次启用时接着搬过来、经验累加。
 * <ul>
 *     <li>单件：整条搬到新键；新键上已经有记录（两边都练过）的，经验相加、按单件上限封顶。</li>
 *     <li>新来源的来源层、类型层加上搬来的单件经验（各自封顶）。原版近战的来源层、原类型层不扣。</li>
 *     <li>单件上的独立特化是原版近战那一族的，搬过去对不上来源，直接取消（特化等级记在来源上，点数不受影响）。</li>
 *     <li>原类型少了满级单件，突破点可能变少；花超了的类型照 {@code SpecMigration.refundOverspent} 的做法整份退回。</li>
 * </ul>
 * 改动先在序列化出来的 NBT 上做，再整份读回去：{@code MasteryData} 没有删单件记录的口子，读回去等于存档重进一次。
 */
public final class SimplySwordsMigration {

    private SimplySwordsMigration() {
    }

    public record Move(String oldKey, @Nullable String oldTypeKey, String newKey, String newTypeKey, long xp) {
    }

    public record Result(List<Move> moves, List<String> refundedTypes, Set<String> clearedOverrides) {

        static final Result NONE = new Result(List.of(), List.of(), Set.of());

        public boolean changed() {
            return !moves.isEmpty();
        }

        public boolean needsNotice() {
            return !refundedTypes.isEmpty() || !clearedOverrides.isEmpty();
        }
    }

    /** 登录时调，要排在 {@code SpecMigration.onLogin} 之前。 */
    public static void onLogin(ServerPlayer player) {
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return;
        }
        Result result = migrate(data, MasteryConfig.serverSnapshot(), SimplySwordsMigration::typeOfItem,
                player.getGameProfile().getName());
        if (result.needsNotice()) {
            player.sendSystemMessage(notice(result).withStyle(ChatFormatting.YELLOW));
        }
    }

    /** 物品现在归本来源的话，给出它在本来源下的类型；不归本来源、物品已不存在返回 null。 */
    @Nullable
    static String typeOfItem(ResourceLocation id) {
        return BuiltInRegistries.ITEM.getOptional(id).map(item -> {
            ResolvedWeapon weapon = WeaponResolver.resolve(new ItemStack(item));
            return weapon != null && WeaponKeys.PROVIDER_SIMPLY_SWORDS.equals(weapon.providerId())
                    ? weapon.type() : null;
        }).orElse(null);
    }

    /**
     * 搬一份玩家数据。只改数据、写日志，不发消息。
     *
     * @param typeOf 物品 id → 本来源下的类型，不归本来源返回 null
     */
    public static Result migrate(MasteryData data, MasteryConfig.Snapshot snapshot,
                                 Function<ResourceLocation, String> typeOf, String player) {
        data.recomputeLevels(snapshot.weaponCurve(), snapshot.typeCurve(), snapshot.overallCurve());

        List<Move> moves = new ArrayList<>();
        Map<String, MasteryData.WeaponRecord> weapons = new TreeMap<>(data.getWeaponsView());
        for (Map.Entry<String, MasteryData.WeaponRecord> entry : weapons.entrySet()) {
            String key = entry.getKey();
            MasteryData.WeaponRecord record = entry.getValue();
            if (record.xp <= 0L || !WeaponKeys.PROVIDER_VANILLA_MELEE.equals(WeaponKeys.providerOf(key))) {
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(key.substring(key.indexOf(WeaponKeys.WEAPON_SEPARATOR) + 1));
            String type = id == null ? null : typeOf.apply(id);
            if (type == null) {
                continue;
            }
            moves.add(new Move(key, record.typeKey,
                    WeaponKeys.weaponKey(WeaponKeys.PROVIDER_SIMPLY_SWORDS, id),
                    WeaponKeys.typeKey(WeaponKeys.PROVIDER_SIMPLY_SWORDS, type), record.xp));
        }
        if (moves.isEmpty()) {
            return Result.NONE;
        }

        Set<String> oldTypes = new TreeSet<>();
        for (Move move : moves) {
            if (move.oldTypeKey() != null) {
                oldTypes.add(move.oldTypeKey());
            }
        }
        // 搬之前就已经花超的类型不归这里管，留给 SpecMigration 照常退、照常提示
        Set<String> overspentBefore = new TreeSet<>();
        for (String typeKey : oldTypes) {
            if (SpecPoints.breakthroughPointsAvailable(data, typeKey, snapshot) < 0) {
                overspentBefore.add(typeKey);
            }
        }

        CompoundTag root = data.serializeNBT();
        long weaponMax = snapshot.weaponCurve().totalXpToReach(snapshot.weaponCurve().getMaxLevel());
        long typeMax = snapshot.typeCurve().totalXpToReach(snapshot.typeCurve().getMaxLevel());
        long overallMax = snapshot.overallCurve().totalXpToReach(snapshot.overallCurve().getMaxLevel());

        Map<String, CompoundTag> weaponTags = byKey(root.getList("Weapons", Tag.TAG_COMPOUND));
        Map<String, CompoundTag> typeTags = byKey(root.getList("Types", Tag.TAG_COMPOUND));
        Map<String, CompoundTag> overallTags = byKey(root.getList("Overalls", Tag.TAG_COMPOUND));
        String overallKey = WeaponKeys.overallKey(WeaponKeys.PROVIDER_SIMPLY_SWORDS);
        Set<String> oldKeys = new TreeSet<>();
        for (Move move : moves) {
            weaponTags.remove(move.oldKey());
            oldKeys.add(move.oldKey());
        }
        for (Move move : moves) {
            CompoundTag weapon = addXp(weaponTags, move.newKey(), move.xp(), weaponMax);
            weapon.putString("T", move.newTypeKey());
            addXp(typeTags, move.newTypeKey(), move.xp(), typeMax);
            addXp(overallTags, overallKey, move.xp(), overallMax);
        }
        root.put("Weapons", toList(weaponTags));
        root.put("Types", toList(typeTags));
        root.put("Overalls", toList(overallTags));

        Set<String> clearedOverrides = new TreeSet<>();
        ListTag specs = root.getList("Specs", Tag.TAG_COMPOUND);
        ListTag keptSpecs = new ListTag();
        for (int i = 0; i < specs.size(); i++) {
            CompoundTag spec = specs.getCompound(i);
            String base = WeaponKeys.specBaseKey(spec.getString("S"));
            if (oldKeys.contains(base)) {
                clearedOverrides.add(base);
            } else {
                keptSpecs.add(spec);
            }
        }
        root.put("Specs", keptSpecs);

        data.deserializeNBT(root);
        data.recomputeLevels(snapshot.weaponCurve(), snapshot.typeCurve(), snapshot.overallCurve());

        List<String> refunded = new ArrayList<>();
        for (String typeKey : oldTypes) {
            if (overspentBefore.contains(typeKey)
                    || SpecPoints.breakthroughPointsAvailable(data, typeKey, snapshot) >= 0) {
                continue;
            }
            AmMod.LOGGER.warn("玩家 {} 的简易刀剑武器改归独立来源后，类型 {} 的突破点不够，整份退回；退回前的突破 {}",
                    player, typeKey, data.getBreakthroughsView().get(typeKey));
            data.clearTypeBreakthroughs(typeKey);
            SpecializationManager.pruneUnusable(data, snapshot.specRules, WeaponKeys.providerOf(typeKey), typeKey);
            refunded.add(typeKey);
        }
        AmMod.LOGGER.info("玩家 {} 有 {} 件简易刀剑武器的记录从原版近战搬到独立来源，取消独立特化 {} 件，退回突破的类型 {}",
                player, moves.size(), clearedOverrides.size(), refunded);
        return new Result(List.copyOf(moves), List.copyOf(refunded), Set.copyOf(clearedOverrides));
    }

    private static Map<String, CompoundTag> byKey(ListTag list) {
        Map<String, CompoundTag> map = new LinkedHashMap<>();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            map.put(tag.getString("K"), tag);
        }
        return map;
    }

    private static ListTag toList(Map<String, CompoundTag> map) {
        ListTag list = new ListTag();
        list.addAll(map.values());
        return list;
    }

    // 和 MasteryData 里加经验的封顶一样：原来就超过上限（服主调低过上限）的原样留着
    private static CompoundTag addXp(Map<String, CompoundTag> map, String key, long amount, long max) {
        CompoundTag tag = map.computeIfAbsent(key, k -> {
            CompoundTag created = new CompoundTag();
            created.putString("K", k);
            return created;
        });
        long current = Math.max(0L, tag.getLong("X"));
        if (current < max) {
            long sum = current + amount;
            if (sum < current) {
                sum = Long.MAX_VALUE;
            }
            tag.putLong("X", Math.min(max, sum));
        }
        return tag;
    }

    static MutableComponent notice(Result result) {
        MutableComponent types = Component.empty();
        for (int i = 0; i < result.refundedTypes().size(); i++) {
            if (i > 0) {
                types.append(Component.translatableWithFallback("msg.albionmastery.simply_swords_moved.separator", "、"));
            }
            String typeKey = result.refundedTypes().get(i);
            types.append(Component.translatable("albionmastery.type." + WeaponKeys.providerOf(typeKey) + "."
                    + WeaponKeys.typeOf(typeKey)));
        }
        int overrides = result.clearedOverrides().size();
        if (result.refundedTypes().isEmpty()) {
            return Component.translatableWithFallback("msg.albionmastery.simply_swords_moved.override",
                    "简易刀剑的武器已改归独立来源，%s 件武器原有的独立特化已取消，请在新来源下重新配置", overrides);
        }
        if (overrides == 0) {
            return Component.translatableWithFallback("msg.albionmastery.simply_swords_moved.breakthrough",
                    "简易刀剑的武器已改归独立来源，%s 的突破点已返还，请重新分配", types);
        }
        return Component.translatableWithFallback("msg.albionmastery.simply_swords_moved.both",
                "简易刀剑的武器已改归独立来源，%s 的突破点已返还，%s 件武器原有的独立特化已取消，请重新分配",
                types, overrides);
    }
}
