package com.flameforge.albionmastery.client.weapon;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.compat.WeaponOverrides;
import com.flameforge.albionmastery.weapon.source.ClientSourceAdapter;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;

// 每次打开专精界面时重建，只是遍历几百个索引项；玩家中途 /tacz reload 换了枪包也能立刻反映。
public final class ClientWeaponRegistry {

    private static final List<String> TYPE_ORDER = List.of(
            "pistol", "smg", "rifle", "shotgun", "sniper", "mg", "rpg", "melee",
            "head", "chest", "legs", "feet");

    private static final List<IWeaponProvider> PROVIDERS = new ArrayList<>();

    static {
        // 可选来源只有过了闸门才登记进来，没装的模组碰不到它的 Provider
        for (ClientSourceAdapter source : ClientSources.all()) {
            PROVIDERS.add(source.provider());
        }
    }

    private static List<WeaponSource> sources = List.of();

    private static Map<String, WeaponEntry> weaponByKey = Map.of();

    private static Map<String, Component> typeNames = Map.of();

    private static boolean dirty = true;

    private ClientWeaponRegistry() {
    }

    public static void registerProvider(IWeaponProvider provider) {
        PROVIDERS.add(provider);
    }

    public static List<WeaponSource> rebuild() {
        dirty = false;
        List<WeaponEntry> collected = new ArrayList<>();
        Map<String, IWeaponProvider> providerById = new LinkedHashMap<>();

        for (IWeaponProvider provider : PROVIDERS) {
            if (!provider.isAvailable()) {
                continue;
            }
            providerById.put(provider.providerId(), provider);
            if (!WeaponKeys.isKnownProvider(provider.providerId())) {
                AmMod.LOGGER.warn("[albionmastery] 武器来源「{}」没有登记进 WeaponKeys.ALL_PROVIDERS，"
                        + "配置里不会有它的专精伤害倍率那一行", provider.providerId());
            }
            try {
                provider.collect(collected);
            } catch (Exception exception) {
                AmMod.LOGGER.error("收集武器清单失败: {}", provider.providerId(), exception);
            }
        }

        Map<String, WeaponSource> sourceMap = new LinkedHashMap<>();
        Map<String, WeaponTypeGroup> groupMap = new LinkedHashMap<>();
        Map<String, WeaponEntry> byKey = new HashMap<>();
        Map<String, Component> names = new HashMap<>();
        Set<String> seen = new HashSet<>();

        for (WeaponEntry entry : collected) {
            // 排除表对所有来源生效：TACZ、拔刀剑、铁魔法这些来源自己建清单，
            // 不经过 WeaponResolver，不在这儿滤一道的话物品不涨经验却还挂在树上
            if (WeaponOverrides.isExcluded(entry.weaponId())) {
                continue;
            }
            if (!seen.add(entry.key())) {
                continue;
            }
            byKey.put(entry.key(), entry);

            String providerId = WeaponKeys.providerOf(entry.key());
            IWeaponProvider provider = providerId == null ? null : providerById.get(providerId);

            WeaponSource source = sourceMap.computeIfAbsent(entry.overallKey(), overallKey ->
                    new WeaponSource(
                            providerId == null ? overallKey : providerId,
                            overallKey,
                            provider == null ? Component.literal(overallKey) : provider.sourceName()));

            WeaponTypeGroup group = groupMap.computeIfAbsent(entry.typeKey(), typeKey -> {
                Component displayName = provider == null
                        ? Component.literal(entry.type()) : provider.typeName(entry.type());
                names.put(typeKey, displayName);
                WeaponTypeGroup created = new WeaponTypeGroup(typeKey, entry.type(), displayName);
                source.types().add(created);
                return created;
            });
            group.weapons().add(entry);
        }

        Comparator<WeaponEntry> weaponOrder = Comparator
                .comparingInt(WeaponEntry::sort)
                .thenComparing((WeaponEntry entry) -> entry.displayName().getString())
                .thenComparing(WeaponEntry::key);
        // 类型之间：枪械那套按预设顺序；不在预设里的（比如拔刀剑用命名空间当类型）
        // 按武器数量降序，内容多的附属包排前面
        Comparator<WeaponTypeGroup> typeOrder = Comparator
                .comparingInt((WeaponTypeGroup group) -> {
                    int index = TYPE_ORDER.indexOf(group.type());
                    return index < 0 ? TYPE_ORDER.size() : index;
                })
                .thenComparingInt(group -> -group.weapons().size())
                .thenComparing(WeaponTypeGroup::type);

        for (WeaponSource source : sourceMap.values()) {
            for (WeaponTypeGroup group : source.types()) {
                group.weapons().sort(weaponOrder);
            }
            source.types().sort(typeOrder);
        }

        List<WeaponSource> result = new ArrayList<>(sourceMap.values());
        result.sort(Comparator.comparingInt((WeaponSource source) -> -source.weaponCount())
                .thenComparing(WeaponSource::id));

        sources = List.copyOf(result);
        weaponByKey = Map.copyOf(byKey);
        typeNames = Map.copyOf(names);
        return sources;
    }

    public static List<WeaponSource> sources() {
        return sources;
    }

    // 升级提示要武器名和图标，玩家可能一次都没开过专精界面，那时注册表还是空的，第一次用到时补建
    public static void ensureBuilt() {
        if (dirty || sources.isEmpty() || anyProviderStale()) {
            rebuild();
        }
    }

    private static boolean anyProviderStale() {
        for (IWeaponProvider provider : PROVIDERS) {
            if (provider.isAvailable() && provider.isStale()) {
                return true;
            }
        }
        return false;
    }

    // 只在可能变了时重建，不在每次开界面时重扫：物品注册表上万件，重扫要卡十几毫秒。
    // 可能变的时机：换存档、收到服务端全量同步、数据包 / 标签重载。
    public static List<WeaponSource> builtSources() {
        ensureBuilt();
        return sources;
    }

    // 该叫的时机：进出存档、收到服务端全量同步（配置可能变了）、标签 / 数据包重载（武器判定读标签）、枪包重载
    public static void invalidate() {
        dirty = true;
    }

    @Nullable
    public static WeaponEntry weaponByKey(@Nullable String key) {
        return key == null ? null : weaponByKey.get(key);
    }

    @Nullable
    public static WeaponTypeGroup typeGroup(String typeKey) {
        for (WeaponSource source : sources) {
            for (WeaponTypeGroup group : source.types()) {
                if (group.key().equals(typeKey)) {
                    return group;
                }
            }
        }
        return null;
    }

    @Nullable
    public static WeaponSource source(String overallKey) {
        for (WeaponSource source : sources) {
            if (source.overallKey().equals(overallKey)) {
                return source;
            }
        }
        return null;
    }

    public static Component typeName(String typeKey) {
        Component name = typeNames.get(typeKey);
        return name == null ? Component.literal(WeaponKeys.typeOf(typeKey)) : name;
    }

    public static Component sourceName(String overallKey) {
        for (WeaponSource source : sources) {
            if (source.overallKey().equals(overallKey)) {
                return source.displayName();
            }
        }
        for (IWeaponProvider provider : PROVIDERS) {
            if (provider.providerId().equals(overallKey) && provider.isAvailable()) {
                return provider.sourceName();
            }
        }
        return Component.literal(overallKey);
    }
}
