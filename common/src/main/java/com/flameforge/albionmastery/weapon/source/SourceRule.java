package com.flameforge.albionmastery.weapon.source;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 一个可选来源的闸门规则：modid、版本怎么取、支持哪段版本（可分几档）、要哪些探测类，
 * 以及这个来源的 Mixin 怎么放行。
 *
 * <p>这里和整个闸门一样不引用游戏、加载器和第三方的类，Mixin 插件阶段也要用。
 */
public final class SourceRule {

    /** 没分档时启用状态里的档名。 */
    public static final String DEFAULT_TIER = "default";

    private final String id;
    private final String modId;
    private final String displayName;
    private SourceVersion.Format format = SourceVersion.Format.LEADING_NUMBERS;
    @Nullable
    private SourceVersion min;
    @Nullable
    private SourceVersion maxExclusive;
    private final Map<String, Range> platformRanges = new LinkedHashMap<>();
    private final List<Tier> tiers = new ArrayList<>();
    private final List<String> probes = new ArrayList<>();
    private final List<TargetPrefix> targetPrefixes = new ArrayList<>();
    private final Map<String, Set<String>> mixinTiers = new LinkedHashMap<>();

    private SourceRule(String id, String modId, String displayName) {
        this.id = id;
        this.modId = modId;
        this.displayName = displayName;
    }

    /**
     * @param modId       来源的 modid，也当闸门里的来源 id 用
     * @param displayName 日志和提示里写的名字
     */
    public static SourceRule of(String modId, String displayName) {
        return new SourceRule(modId, modId, displayName);
    }

    public SourceRule format(SourceVersion.Format format) {
        this.format = format;
        return this;
    }

    /**
     * 支持的版本区间 [min, maxExclusive)，传 null 表示那一头不限。
     */
    public SourceRule supports(@Nullable String min, @Nullable String maxExclusive) {
        this.min = min == null ? null : SourceVersion.of(min);
        this.maxExclusive = maxExclusive == null ? null : SourceVersion.of(maxExclusive);
        return this;
    }

    /**
     * 某个平台单独的支持区间，盖过 {@link #supports} 的通用区间；没写的平台用通用区间。
     * 平台名是 {@link SourceEnvironment#platform()} 的返回值。
     */
    public SourceRule supportsOn(String platform, @Nullable String min, @Nullable String maxExclusive) {
        platformRanges.put(platform, new Range(min == null ? null : SourceVersion.of(min),
                maxExclusive == null ? null : SourceVersion.of(maxExclusive)));
        return this;
    }

    /**
     * 版本档 [min, maxExclusive)。按添加顺序匹配，第一个对上的就是当前档；
     * 档只用来挑 Mixin 变体和适配实现，支持范围仍由 {@link #supports} 决定。
     */
    public SourceRule tier(String name, @Nullable String min, @Nullable String maxExclusive) {
        tiers.add(new Tier(name, min == null ? null : SourceVersion.of(min),
                maxExclusive == null ? null : SourceVersion.of(maxExclusive)));
        return this;
    }

    /**
     * 这个来源的 jar 里必须有的类（全名）。缺一个就判「装了但不支持」，
     * 用来认出同 modid 的另一个模组（原版 SlashBlade 和 Resharped）。
     */
    public SourceRule probe(String className) {
        probes.add(className);
        return this;
    }

    /**
     * 目标类在这个包前缀下的 Mixin，只在来源启用、且 {@code alsoRequired} 里的模组都装着时应用。
     * 多条前缀都对上时取最长的那条。
     */
    public SourceRule mixinTargets(String packagePrefix, String... alsoRequired) {
        targetPrefixes.add(new TargetPrefix(packagePrefix, this, Arrays.asList(alsoRequired)));
        return this;
    }

    /**
     * 某个 Mixin 只在这些版本档应用。{@code mixinName} 写配置里那样的相对名，如 {@code "GunHandlingMixin"}、
     * {@code "range.FireballSpellRangeMixin"}。
     */
    public SourceRule mixinOnlyIn(String mixinName, String... tierNames) {
        mixinTiers.computeIfAbsent(mixinName, key -> new HashSet<>()).addAll(Arrays.asList(tierNames));
        return this;
    }

    public String id() {
        return id;
    }

    public String modId() {
        return modId;
    }

    public String displayName() {
        return displayName;
    }

    public SourceVersion.Format versionFormat() {
        return format;
    }

    @Nullable
    public SourceVersion min() {
        return min;
    }

    @Nullable
    public SourceVersion maxExclusive() {
        return maxExclusive;
    }

    /** 这个平台上的下限：有单独区间用单独的，没有用通用的。 */
    @Nullable
    public SourceVersion min(String platform) {
        Range range = platformRanges.get(platform);
        return range == null ? min : range.min;
    }

    @Nullable
    public SourceVersion maxExclusive(String platform) {
        Range range = platformRanges.get(platform);
        return range == null ? maxExclusive : range.maxExclusive;
    }

    public List<String> probes() {
        return Collections.unmodifiableList(probes);
    }

    public List<TargetPrefix> targetPrefixes() {
        return Collections.unmodifiableList(targetPrefixes);
    }

    public Map<String, Set<String>> mixinTiers() {
        return Collections.unmodifiableMap(mixinTiers);
    }

    /**
     * 版本在支持范围里时属于哪一档；没分档返回 {@link #DEFAULT_TIER}，分了档但一档都没对上返回 null。
     */
    @Nullable
    public String tierOf(SourceVersion version) {
        if (tiers.isEmpty()) {
            return DEFAULT_TIER;
        }
        for (Tier tier : tiers) {
            if (version.within(tier.min, tier.maxExclusive)) {
                return tier.name;
            }
        }
        return null;
    }

    /**
     * 支持范围的写法，日志用：{@code >= 1.1}、{@code >= 1.1.4, < 1.3}、{@code any}。
     */
    public String rangeText() {
        return rangeText(min, maxExclusive);
    }

    public String rangeText(String platform) {
        return rangeText(min(platform), maxExclusive(platform));
    }

    private static String rangeText(@Nullable SourceVersion min, @Nullable SourceVersion maxExclusive) {
        if (min == null && maxExclusive == null) {
            return "any";
        }
        if (maxExclusive == null) {
            return ">= " + min;
        }
        if (min == null) {
            return "< " + maxExclusive;
        }
        return ">= " + min + ", < " + maxExclusive;
    }

    private record Range(@Nullable SourceVersion min, @Nullable SourceVersion maxExclusive) {
    }

    private record Tier(String name, @Nullable SourceVersion min, @Nullable SourceVersion maxExclusive) {
    }

    /**
     * Mixin 目标包前缀和它属于哪个来源。
     */
    public record TargetPrefix(String prefix, SourceRule rule, List<String> alsoRequired) {
    }
}
