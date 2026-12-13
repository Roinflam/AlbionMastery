package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.AMIds;
import com.flameforge.albionmastery.AmMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

// 模组自己写基类、不继承原版武器类的武器靠这张表认出来：灾变的武器是 Cataclysm_Weapon_Item extends Item，诡厄的镰、锤、匕首是 TieredItem 直接子类，额外植物学的锤继承的是镐
// 内置表之外还有配置 extraWeapons / notWeapons，随服务端快照同步，两端认同一张表；两张表都能写 #命名空间:标签，也能写带 * 的通配
// 先后：排除 → 配置里的物品 → 配置里的标签和通配（先写的先中）→ 内置物品 → 内置标签
public final class WeaponOverrides {

    public static final String SWORD = "sword";

    public static final String AXE = "axe";

    public static final String TRIDENT = "trident";

    public static final String OTHER = "other";

    public static final String BOW = "bow";

    public static final String CROSSBOW = "crossbow";

    private static final Set<String> VALID = Set.of(SWORD, AXE, TRIDENT, OTHER, BOW, CROSSBOW);

    private static final Map<String, String> BUILT_IN = buildBuiltIn();

    private static volatile Map<String, String> extra = Map.of();

    private static volatile Set<String> excluded = Set.of();

    private record Rule(@Nullable TagKey<Item> tag, @Nullable Pattern pattern, String type) {

        boolean matches(String id, @Nullable Item item) {
            if (pattern != null) {
                return pattern.matcher(id).matches();
            }
            return item != null && item.builtInRegistryHolder().is(tag);
        }

        // Pattern 没有按内容判等，apply() 比较新旧表时要靠这个
        @Override
        public boolean equals(Object o) {
            return o instanceof Rule r && type.equals(r.type) && Objects.equals(tag, r.tag)
                    && (pattern == null ? r.pattern == null : r.pattern != null && pattern.pattern().equals(r.pattern.pattern()));
        }

        @Override
        public int hashCode() {
            return Objects.hash(tag, pattern == null ? null : pattern.pattern(), type);
        }
    }

    private static final List<Rule> BUILT_IN_TAGS = buildBuiltInTags();

    private static volatile List<Rule> extraTags = List.of();

    private static volatile List<Rule> excludedTags = List.of();

    // 连服务端玩时本机的 albionmastery-common.toml 一被写，Forge 会重载配置、把这张表刷成本地的空表，盖掉服务端同步来的补录
    // 所以同步过之后，本地配置的刷新一律让路
    private static volatile boolean fromServer;

    private WeaponOverrides() {
    }

    @Nullable
    public static String typeOf(@Nullable ResourceLocation id) {
        return id == null ? null : typeOf(id, BuiltInRegistries.ITEM.getOptional(id).orElse(null));
    }

    @Nullable
    public static String typeOf(Item item) {
        return typeOf(BuiltInRegistries.ITEM.getKey(item), item);
    }

    @Nullable
    private static String typeOf(ResourceLocation id, @Nullable Item item) {
        String key = id.toString();
        if (excluded.contains(key) || inAny(key, item, excludedTags)) {
            return null;
        }
        String type = extra.get(key);
        if (type == null) {
            type = byRule(key, item, extraTags);
        }
        if (type == null) {
            type = BUILT_IN.get(key);
        }
        return type != null ? type : byRule(key, item, BUILT_IN_TAGS);
    }

    public static boolean isExcluded(@Nullable ResourceLocation id) {
        if (id == null) {
            return false;
        }
        String key = id.toString();
        if (excluded.contains(key)) {
            return true;
        }
        // 传进来的不一定是物品 id（拔刀剑是刀名、法术是法术 id），查不到物品就只按 id 比
        return !excludedTags.isEmpty() && inAny(key, BuiltInRegistries.ITEM.getOptional(id).orElse(null), excludedTags);
    }

    public static boolean isExcluded(Item item) {
        String key = BuiltInRegistries.ITEM.getKey(item).toString();
        return excluded.contains(key) || inAny(key, item, excludedTags);
    }

    @Nullable
    private static String byRule(String id, @Nullable Item item, List<Rule> rules) {
        for (Rule rule : rules) {
            if (rule.matches(id, item)) {
                return rule.type();
            }
        }
        return null;
    }

    private static boolean inAny(String id, @Nullable Item item, List<Rule> rules) {
        for (Rule rule : rules) {
            if (rule.matches(id, item)) {
                return true;
            }
        }
        return false;
    }

    // 服务端刷新配置快照时调，客户端收到服务端快照时调：两端读同一份列表，不会出现服务端认这是武器、客户端不认
    public static boolean applyFromServer(List<String> extraEntries, List<String> excludedEntries) {
        boolean changed = apply(extraEntries, excludedEntries);
        fromServer = true;
        return changed;
    }

    public static boolean applyFromConfig(List<String> extraEntries, List<String> excludedEntries) {
        if (fromServer) {
            return false;
        }
        return apply(extraEntries, excludedEntries);
    }

    public static void clearServerData() {
        fromServer = false;
    }

    public static boolean apply(List<String> extraEntries, List<String> excludedEntries) {
        Map<String, String> parsed = new HashMap<>();
        List<Rule> parsedTags = new ArrayList<>();
        for (String entry : extraEntries) {
            if (entry == null || entry.isBlank()) {
                continue;
            }
            String text = entry.trim();
            int split = text.indexOf('=');
            String rawId = (split < 0 ? text : text.substring(0, split)).trim();
            String type = split < 0 ? OTHER : text.substring(split + 1).trim().toLowerCase(Locale.ROOT);
            if (rawId.startsWith("#")) {
                TagKey<Item> tag = tagOf(rawId);
                if (tag == null) {
                    AmMod.LOGGER.warn("[albionmastery] extraWeapons 里的标签不合法，已跳过：{}", entry);
                } else if (!VALID.contains(type)) {
                    AmMod.LOGGER.warn("[albionmastery] extraWeapons 里的类型无法识别（只能是 {}），已跳过：{}",
                            VALID, entry);
                } else {
                    parsedTags.add(new Rule(tag, null, type));
                }
                continue;
            }
            if (rawId.indexOf('*') >= 0) {
                Pattern pattern = globOf(rawId);
                if (pattern == null) {
                    AmMod.LOGGER.warn("[albionmastery] extraWeapons 里的通配写法不合法，已跳过：{}", entry);
                } else if (!VALID.contains(type)) {
                    AmMod.LOGGER.warn("[albionmastery] extraWeapons 里的类型无法识别（只能是 {}），已跳过：{}",
                            VALID, entry);
                } else {
                    parsedTags.add(new Rule(null, pattern, type));
                }
                continue;
            }
            String id = normalize(rawId);
            if (id == null) {
                AmMod.LOGGER.warn("[albionmastery] extraWeapons 里的物品 id 不合法，已跳过：{}", entry);
                continue;
            }
            if (!VALID.contains(type)) {
                AmMod.LOGGER.warn("[albionmastery] extraWeapons 里的类型无法识别（只能是 {}），已跳过：{}",
                        VALID, entry);
                continue;
            }
            if (!id.equals(rawId)) {
                // 漏了命名空间、写了大写时不默默忽略，免得服主只能靠试错发现
                AmMod.LOGGER.info("[albionmastery] extraWeapons 的 {} 已按 {} 处理", rawId, id);
            }
            parsed.put(id, type);
        }
        Set<String> dropped = new HashSet<>();
        List<Rule> droppedTags = new ArrayList<>();
        for (String entry : excludedEntries) {
            if (entry == null || entry.isBlank()) {
                continue;
            }
            String raw = entry.trim();
            if (raw.startsWith("#")) {
                TagKey<Item> tag = tagOf(raw);
                if (tag == null) {
                    AmMod.LOGGER.warn("[albionmastery] notWeapons 里的标签不合法，已跳过：{}", entry);
                } else {
                    droppedTags.add(new Rule(tag, null, ""));
                }
                continue;
            }
            if (raw.indexOf('*') >= 0) {
                Pattern pattern = globOf(raw);
                if (pattern == null) {
                    AmMod.LOGGER.warn("[albionmastery] notWeapons 里的通配写法不合法，已跳过：{}", entry);
                } else {
                    droppedTags.add(new Rule(null, pattern, ""));
                }
                continue;
            }
            String id = normalize(raw);
            if (id == null) {
                AmMod.LOGGER.warn("[albionmastery] notWeapons 里的物品 id 不合法，已跳过：{}", entry);
                continue;
            }
            if (!id.equals(raw)) {
                AmMod.LOGGER.info("[albionmastery] notWeapons 的 {} 已按 {} 处理", raw, id);
            }
            dropped.add(id);
        }
        boolean changed = !parsed.equals(extra) || !dropped.equals(excluded)
                || !parsedTags.equals(extraTags) || !droppedTags.equals(excludedTags);
        extra = Map.copyOf(parsed);
        excluded = Set.copyOf(dropped);
        extraTags = List.copyOf(parsedTags);
        excludedTags = List.copyOf(droppedTags);
        return changed;
    }

    @Nullable
    private static TagKey<Item> tagOf(String raw) {
        ResourceLocation id = ResourceLocation.tryParse(raw.substring(1).trim().toLowerCase(Locale.ROOT));
        return id == null ? null : TagKey.create(Registries.ITEM, id);
    }

    @Nullable
    static Pattern globOf(String raw) {
        String text = raw.trim().toLowerCase(Locale.ROOT);
        if (text.indexOf(':') < 0) {
            text = "*:" + text;
        }
        if (text.indexOf(':') != text.lastIndexOf(':') || !text.matches("[a-z0-9_.\\-/:*]+")) {
            return null;
        }
        StringBuilder regex = new StringBuilder();
        int start = 0;
        for (int star = text.indexOf('*'); star >= 0; star = text.indexOf('*', start)) {
            if (star > start) {
                regex.append(Pattern.quote(text.substring(start, star)));
            }
            regex.append(".*");
            start = star + 1;
        }
        if (start < text.length()) {
            regex.append(Pattern.quote(text.substring(start)));
        }
        return Pattern.compile(regex.toString());
    }

    @Nullable
    private static String normalize(String raw) {
        ResourceLocation id = ResourceLocation.tryParse(raw.toLowerCase(Locale.ROOT));
        return id == null ? null : id.toString();
    }

    // 只收确实是武器、但类不对认不出来的；有正常物品类的不用写
    private static Map<String, String> buildBuiltIn() {
        Map<String, String> map = new HashMap<>();

        map.put("cataclysm:the_incinerator", SWORD);
        map.put("cataclysm:the_annihilator", SWORD);
        map.put("cataclysm:the_immolator", SWORD);
        map.put("cataclysm:meat_shredder", AXE);
        map.put("cataclysm:soul_render", AXE);
        map.put("cataclysm:coral_spear", TRIDENT);
        map.put("cataclysm:coral_bardiche", TRIDENT);
        map.put("cataclysm:ancient_spear", OTHER);
        map.put("cataclysm:ceraunus", OTHER);
        map.put("cataclysm:astrape", OTHER);
        map.put("cataclysm:tidal_claws", OTHER);
        map.put("cataclysm:gauntlet_of_guard", OTHER);
        map.put("cataclysm:gauntlet_of_bulwark", OTHER);
        map.put("cataclysm:gauntlet_of_maelstrom", OTHER);
        // 这三件代码上是镐，模组自己的描述里写明是战锤
        map.put("cataclysm:brontes", OTHER);
        map.put("cataclysm:infernal_forge", OTHER);
        map.put("cataclysm:void_forge", OTHER);
        // 诅咒之弓继承的是 ProjectileWeaponItem，不是 BowItem
        map.put("cataclysm:cursed_bow", BOW);

        for (String material : new String[]{"manasteel", "elementium", "terrasteel", "gaia", "photonium",
                "shadowium", "aerialite", "orichalcos", "rhein"}) {
            map.put("extrabotany:" + material + "_hammer", OTHER);
        }

        for (String id : new String[]{"dark_scythe", "dark_metal_scythe", "death_scythe", "great_hammer",
                "bonehead_hammer", "fanged_dagger", "hungry_dagger", "iron_ice_axe", "reinforced_ice_axe"}) {
            map.put("goety:" + id, OTHER);
        }

        map.put("biomancy:mob_claw", OTHER);
        map.put("biomancy:ravenous_claws", OTHER);

        // 农夫乐事的平底锅是方块物品，带攻击力和击退，玩家拿它当武器用
        map.put("farmersdelight:skillet", OTHER);

        // Jerotes Village 的弹弓、投石索：主手拿着，把副手的投团打出去
        map.put("jerotesvillage:wooden_slingshot", BOW);
        map.put("jerotesvillage:leather_sling", BOW);

        return Map.copyOf(map);
    }

    private static List<Rule> buildBuiltInTags() {
        List<Rule> rules = new ArrayList<>();
        // Jerotes 系列的匕首、锤、连枷、矛、长枪、钳、镰不继承剑斧，它按类型打了自己的标签，附属也往里加
        for (String path : new String[]{"daggers", "hammers", "flails", "maces", "spears", "pikes", "pincers",
                "scythes"}) {
            rules.add(new Rule(TagKey.create(Registries.ITEM, AMIds.of("jerotes", path)), null, OTHER));
        }
        return List.copyOf(rules);
    }
}
