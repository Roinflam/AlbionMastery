package com.flameforge.albionmastery.compat.simplyswords;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;

/**
 * 简易刀剑的武器种类怎么认，照抄它的 WeaponImplicitRegistry.resolveWeaponType：那个方法是私有的，1.56 及更早也没有。
 * 不碰物品注册表，迁移的检查要在没有游戏环境的单测里跑。
 */
final class SimplySwordsKinds {

    static final String TYPE_OTHER = "other";

    /** 标签的登记顺序，同一件物品打了几个种类标签时取第一个。 */
    static final List<String> TAG_ORDER = List.of(
            "rapier", "cutlass", "sai", "dagger", "claymore", "longsword", "greathammer", "hammer", "katana",
            "spear", "glaive", "halberd", "warglaive", "chakram", "scythe", "greataxe", "twinblade");

    // 按名字后缀猜，顺序照抄它的：greathammer 要排在 hammer 前面，不然巨锤会被认成锤
    private static final List<String> PATH_ORDER = List.of(
            "greathammer", "greataxe", "twinblade", "longsword", "warglaive", "claymore", "chakram", "cutlass",
            "rapier", "katana", "scythe", "halberd", "glaive", "hammer", "spear", "dagger", "sai");

    /** 独特武器的名字里看不出种类，它自己逐件登记了一份。 */
    private static final Map<String, String> UNIQUE_KINDS = Map.ofEntries(
            Map.entry("watcher_claymore", "claymore"), Map.entry("the_devourer", "claymore"),
            Map.entry("brimstone_claymore", "claymore"), Map.entry("storms_edge", "twinblade"),
            Map.entry("stormbringer", "longsword"), Map.entry("bramblethorn", "rapier"),
            Map.entry("watching_warglaive", "warglaive"), Map.entry("toxic_longsword", "longsword"),
            Map.entry("emberblade", "longsword"), Map.entry("frostfall", "hammer"),
            Map.entry("soulpyre", "greataxe"), Map.entry("molten_edge", "greataxe"),
            Map.entry("livyatan", "greataxe"), Map.entry("icewhisper", "halberd"),
            Map.entry("arcanethyst", "halberd"), Map.entry("thunderbrand", "halberd"),
            Map.entry("hearthflame", "greathammer"), Map.entry("twisted_blade", "claymore"),
            Map.entry("soulrender", "scythe"), Map.entry("soulstalker", "scythe"),
            Map.entry("soulkeeper", "greathammer"), Map.entry("soulstealer", "dagger"),
            Map.entry("mjolnir", "hammer"), Map.entry("slumbering_lichblade", "claymore"),
            Map.entry("waking_lichblade", "claymore"), Map.entry("awakened_lichblade", "claymore"),
            Map.entry("shadowsting", "rapier"), Map.entry("dormant_relic", "longsword"),
            Map.entry("tainted_relic", "longsword"), Map.entry("righteous_relic", "longsword"),
            Map.entry("sunfire", "longsword"), Map.entry("harbinger", "longsword"),
            Map.entry("whisperwind", "katana"), Map.entry("dreadwhisper", "katana"),
            Map.entry("emberlash", "dagger"), Map.entry("waxweaver", "claymore"),
            Map.entry("hiveheart", "greathammer"), Map.entry("stars_edge", "twinblade"),
            Map.entry("sword_on_a_stick", "spear"), Map.entry("wickpiercer", "spear"),
            Map.entry("gloampiercer", "spear"), Map.entry("tempest", "chakram"),
            Map.entry("flamewind", "glaive"), Map.entry("stormscale", "glaive"),
            Map.entry("ionbound_stormscale", "glaive"), Map.entry("ribboncleaver", "claymore"),
            Map.entry("riftmane", "claymore"), Map.entry("dawnquiver", "claymore"),
            Map.entry("magiscythe", "scythe"), Map.entry("magiblade", "twinblade"),
            Map.entry("magispear", "spear"), Map.entry("enigma", "claymore"),
            Map.entry("caelestis", "claymore"), Map.entry("wraithfang", "cutlass"),
            Map.entry("wraithmaw", "cutlass"), Map.entry("bloodwake", "cutlass"),
            Map.entry("chompolotl", "chakram"), Map.entry("dreadtide", "twinblade"));

    private SimplySwordsKinds() {
    }

    @Nullable
    static String uniqueKind(String path) {
        return UNIQUE_KINDS.get(path);
    }

    /** 它自己的剑（命名空间 simplyswords、没打种类标签）按名字归哪类。 */
    static String kindOfOwnSword(String path) {
        String unique = UNIQUE_KINDS.get(path);
        if (unique != null) {
            return unique;
        }
        String kind = kindFromPath(path);
        return kind == null ? TYPE_OTHER : kind;
    }

    @Nullable
    static String kindFromPath(String path) {
        for (String kind : PATH_ORDER) {
            if (path.endsWith("_" + kind) || path.equals(kind) || path.contains("/" + kind)) {
                return kind;
            }
        }
        return null;
    }
}
