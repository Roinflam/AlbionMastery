package com.flameforge.albionmastery.weapon.source;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 来源模组的版本号：先按各来源的写法规范化成纯数字段，再逐段比较。
 *
 * <p>不用平台的版本类：FML 的 Maven 规则会把 {@code 1.21-3.8.10} 排在 {@code 1.21.1-3.8.0} 前面，
 * Fabric 的 SemVer 又把 {@code -hotfix}、{@code -forge1.2.0-hotfix} 当成预发布段。
 * 这里只看数字，缺的段按 0 算（{@code 1.1} 等于 {@code 1.1.0}）。
 */
public final class SourceVersion implements Comparable<SourceVersion> {

    private static final Pattern LEADING = Pattern.compile("^\\s*[vV]?(\\d+(?:\\.\\d+)*)");

    // 只认 1.16～1.29 这样的游戏版本前缀，免得把 TACZ 的 1.1.4- 当成前缀剥掉
    private static final Pattern GAME_PREFIX = Pattern.compile("^\\s*1\\.(?:1[6-9]|2\\d)(?:\\.\\d+)?-");

    // TaCZ: Refabricated 的版本是 1.0.1-forge1.2.0-hotfix+mc1.20.1，嵌着的上游版本才是判档要看的
    private static final Pattern EMBEDDED_UPSTREAM = Pattern.compile("(?:forge|neo)(\\d+(?:\\.\\d+)*)");

    private final int[] parts;

    private SourceVersion(int[] parts) {
        this.parts = parts;
    }

    /**
     * 版本串的提取规则。
     */
    @FunctionalInterface
    public interface Format {

        /** 取开头的数字段：{@code 1.8.62}、{@code 2.0.2-1.21.1}、{@code 1.1.8-hotfix2}。 */
        Format LEADING_NUMBERS = SourceVersion::leading;

        /** 先去掉游戏版本前缀：{@code 1.20.1-3.4.0.1}、{@code 1.21-3.8.10}；没有前缀的照开头取。 */
        Format STRIP_GAME_PREFIX = raw -> leading(GAME_PREFIX.matcher(raw).replaceFirst(""));

        /** 有嵌着的上游版本（{@code forge1.2.0}、{@code neo1.2.0}）就取它，否则照开头取。 */
        Format EMBEDDED_UPSTREAM_OR_LEADING = raw -> {
            Matcher matcher = EMBEDDED_UPSTREAM.matcher(raw);
            return matcher.find() ? of(matcher.group(1)) : leading(raw);
        };

        /**
         * @return 认不出返回 null
         */
        @Nullable
        SourceVersion extract(String raw);
    }

    /**
     * 按纯数字段写法建版本，如 {@code "1.1.4"}。
     */
    public static SourceVersion of(String dotted) {
        String[] tokens = dotted.trim().split("\\.");
        int[] parts = new int[tokens.length];
        for (int i = 0; i < tokens.length; i++) {
            parts[i] = Integer.parseInt(tokens[i]);
        }
        return new SourceVersion(parts);
    }

    @Nullable
    private static SourceVersion leading(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        Matcher matcher = LEADING.matcher(raw);
        if (!matcher.find()) {
            return null;
        }
        try {
            return of(matcher.group(1));
        } catch (NumberFormatException overflow) {
            return null;
        }
    }

    @Override
    public int compareTo(SourceVersion other) {
        int length = Math.max(parts.length, other.parts.length);
        for (int i = 0; i < length; i++) {
            int a = i < parts.length ? parts[i] : 0;
            int b = i < other.parts.length ? other.parts[i] : 0;
            if (a != b) {
                return Integer.compare(a, b);
            }
        }
        return 0;
    }

    /**
     * 是否落在 [min, maxExclusive) 里，两头为 null 表示不限。
     */
    public boolean within(@Nullable SourceVersion min, @Nullable SourceVersion maxExclusive) {
        return (min == null || compareTo(min) >= 0) && (maxExclusive == null || compareTo(maxExclusive) < 0);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof SourceVersion version && compareTo(version) == 0;
    }

    @Override
    public int hashCode() {
        int end = parts.length;
        while (end > 0 && parts[end - 1] == 0) {
            end--;
        }
        return Arrays.hashCode(Arrays.copyOf(parts, end));
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                builder.append('.');
            }
            builder.append(parts[i]);
        }
        return builder.toString();
    }
}
