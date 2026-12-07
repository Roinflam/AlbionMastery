package com.flameforge.albionmastery.config;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.item.TomeTier;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 专精之书进哪些战利品表。每行「战利品表=档位=概率」，表名可以带 * 通配
 * （如 {@code dungeons_arise:chests/*_treasure}）；同一张表同一档命中多行时取概率最高的一行。
 */
public final class TomeLoot {

    public static final TomeLoot EMPTY = new TomeLoot(Map.of(), List.of());

    // 模组的表只在装了那个模组时才会加载，没装的行不起作用
    public static final List<String> DEFAULTS = List.of(
            "minecraft:chests/simple_dungeon=adept=0.05",
            "minecraft:chests/abandoned_mineshaft=adept=0.04",
            "minecraft:chests/desert_pyramid=adept=0.05",
            "minecraft:chests/jungle_temple=adept=0.05",
            "minecraft:chests/nether_bridge=adept=0.05",
            "minecraft:chests/pillager_outpost=adept=0.05",
            "twilightforest:chests/hill_1=adept=0.04",
            "dungeons_arise:chests/*_normal=adept=0.02",
            "minecraft:chests/stronghold_library=expert=0.05",
            "minecraft:chests/woodland_mansion=expert=0.04",
            "minecraft:chests/bastion_treasure=expert=0.06",
            "twilightforest:chests/hill_2=expert=0.04",
            "twilightforest:chests/tower_library=expert=0.04",
            "twilightforest:chests/labyrinth_room=expert=0.03",
            "dungeons_arise:chests/*_treasure=expert=0.03",
            "aether:chests/dungeon/bronze/bronze_dungeon_reward=expert=0.08",
            "minecraft:chests/ancient_city=master=0.04",
            "minecraft:chests/end_city_treasure=master=0.03",
            "twilightforest:chests/hill_3=master=0.04",
            "twilightforest:chests/labyrinth_vault=master=0.05",
            "twilightforest:chests/stronghold_cache=master=0.04",
            "twilightforest:chests/darktower_cache=master=0.04",
            "aether:chests/dungeon/silver/silver_dungeon_reward=master=0.08",
            "cataclysm:chests/*_treasure=master=0.03",
            "legendary_monsters:chests/*luxury*=master=0.03",
            "minecraft:chests/ancient_city=grandmaster=0.015",
            "minecraft:chests/end_city_treasure=grandmaster=0.01",
            "twilightforest:chests/labyrinth_vault_jackpot=grandmaster=0.06",
            "twilightforest:chests/darktower_boss=grandmaster=0.05",
            "twilightforest:chests/troll_vault=grandmaster=0.04",
            "twilightforest:chests/aurora_room=grandmaster=0.03",
            "aether:chests/dungeon/gold/gold_dungeon_reward=grandmaster=0.08",
            "block_factorys_bosses:chests/underworld_arena_vault=grandmaster=0.04",
            "minecraft:chests/ancient_city=elder=0.004",
            "minecraft:chests/end_city_treasure=elder=0.003",
            "twilightforest:chests/stronghold_boss=elder=0.03",
            "twilightforest:chests/troll_vault_with_lamp=elder=0.03",
            "aether:chests/dungeon/gold/gold_dungeon_reward=elder=0.03",
            "deep_aether:chests/dungeon/brass/brass_dungeon_reward=elder=0.03",
            "lost_aether_content:chests/platinum_treasure_loot=elder=0.03",
            "block_factorys_bosses:chests/underworld_arena_vault=elder=0.015");

    private final Map<ResourceLocation, Map<TomeTier, Float>> exact;
    private final List<Wildcard> wildcards;

    private record Wildcard(Pattern pattern, TomeTier tier, float chance) {
    }

    private TomeLoot(Map<ResourceLocation, Map<TomeTier, Float>> exact, List<Wildcard> wildcards) {
        this.exact = exact;
        this.wildcards = wildcards;
    }

    public static TomeLoot parse(List<? extends String> lines) {
        Map<ResourceLocation, Map<TomeTier, Float>> exact = new HashMap<>();
        List<Wildcard> wildcards = new ArrayList<>();
        for (String line : lines) {
            if (line == null || line.isBlank()) {
                continue;
            }
            String[] parts = line.split("=");
            TomeTier tier = parts.length == 3 ? TomeTier.byId(parts[1]) : null;
            float chance = -1.0F;
            if (tier != null) {
                try {
                    chance = Math.min(1.0F, Float.parseFloat(parts[2].trim()));
                } catch (NumberFormatException ignored) {
                }
            }
            String table = parts[0].trim();
            if (tier == null || !(chance > 0.0F) || table.isEmpty()) {
                AmMod.LOGGER.warn("[albionmastery] tome.loot 写错了，跳过：{}", line);
                continue;
            }
            if (table.indexOf('*') >= 0) {
                wildcards.add(new Wildcard(wildcard(table), tier, chance));
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(table);
            if (id == null) {
                AmMod.LOGGER.warn("[albionmastery] tome.loot 写错了，跳过：{}", line);
                continue;
            }
            exact.computeIfAbsent(id, key -> new EnumMap<>(TomeTier.class)).merge(tier, chance, Math::max);
        }
        return new TomeLoot(exact, wildcards);
    }

    private static Pattern wildcard(String table) {
        StringBuilder regex = new StringBuilder();
        for (String piece : table.split("[*]", -1)) {
            if (regex.length() > 0) {
                regex.append(".*");
            }
            regex.append(Pattern.quote(piece));
        }
        return Pattern.compile(regex.toString());
    }

    /** 这张表各档的概率，没有就是空表。 */
    public Map<TomeTier, Float> chancesFor(ResourceLocation table) {
        Map<TomeTier, Float> found = this.exact.get(table);
        if (this.wildcards.isEmpty()) {
            return found == null ? Map.of() : found;
        }
        Map<TomeTier, Float> out = new EnumMap<>(TomeTier.class);
        if (found != null) {
            out.putAll(found);
        }
        String name = table.toString();
        for (Wildcard wildcard : this.wildcards) {
            if (wildcard.pattern().matcher(name).matches()) {
                out.merge(wildcard.tier(), wildcard.chance(), Math::max);
            }
        }
        return out;
    }
}
