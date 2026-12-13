package com.flameforge.albionmastery.weapon.source;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// 登记适配器、注册事件处理器、Mixin 插件放不放行、各处的「装没装」问的都是这一张表，不会出现 Mixin 应用了处理器却没注册
// Mixin 插件阶段就会用到，这个类和规则表都不能引用游戏、加载器和第三方的类
public final class SourceGate {

    @Nullable
    private static volatile SourceEnvironment environment;

    private static final Map<String, SourceRule> RULES = indexRules();

    private static final Map<String, SourceStatus> STATUS = new ConcurrentHashMap<>();

    private SourceGate() {
    }

    private static Map<String, SourceRule> indexRules() {
        Map<String, SourceRule> rules = new LinkedHashMap<>();
        for (SourceRule rule : SourceGateRules.all()) {
            if (rules.put(rule.id(), rule) != null) {
                throw new IllegalStateException("Duplicate source gate rule: " + rule.id());
            }
        }
        return Collections.unmodifiableMap(rules);
    }

    // Mixin 插件和模组入口都会调，先装的生效
    public static synchronized void install(SourceEnvironment env) {
        if (environment == null) {
            environment = env;
        }
    }

    // 只给单元测试换环境用
    static synchronized void replaceEnvironment(SourceEnvironment env) {
        environment = env;
        STATUS.clear();
    }

    public static boolean isInstalled() {
        return environment != null;
    }

    public static SourceStatus status(String sourceId) {
        SourceStatus cached = STATUS.get(sourceId);
        if (cached != null) {
            return cached;
        }
        SourceRule rule = RULES.get(sourceId);
        if (rule == null) {
            throw new IllegalArgumentException("No source gate rule for " + sourceId);
        }
        SourceStatus status = evaluate(rule, env());
        STATUS.put(sourceId, status);
        return status;
    }

    public static boolean isEnabled(String sourceId) {
        return status(sourceId).enabled();
    }

    @Nullable
    public static String tier(String sourceId) {
        SourceStatus status = status(sourceId);
        return status.enabled() ? status.tier() : null;
    }

    public static boolean isModPresent(String modId) {
        return env().modVersion(modId) != null;
    }

    public static String platform() {
        return env().platform();
    }

    public static List<SourceRule> rules() {
        return new ArrayList<>(RULES.values());
    }

    public static List<SourceStatus> unsupported() {
        List<SourceStatus> out = new ArrayList<>();
        for (String id : RULES.keySet()) {
            SourceStatus status = status(id);
            if (status.unsupported()) {
                out.add(status);
            }
        }
        return out;
    }

    private static SourceEnvironment env() {
        SourceEnvironment env = environment;
        if (env == null) {
            throw new IllegalStateException("Source gate queried before the platform environment was installed");
        }
        return env;
    }

    static SourceStatus evaluate(SourceRule rule, SourceEnvironment env) {
        String raw = env.modVersion(rule.modId());
        if (raw == null) {
            return new SourceStatus(rule, SourceStatus.State.ABSENT, SourceStatus.Reason.NONE, null, null, null);
        }
        SourceVersion version = rule.versionFormat().extract(raw);
        if (version == null) {
            return new SourceStatus(rule, SourceStatus.State.UNSUPPORTED, SourceStatus.Reason.VERSION_UNREADABLE,
                    raw, null, null);
        }
        String platform = env.platform();
        if (!version.within(rule.min(platform), rule.maxExclusive(platform))) {
            return new SourceStatus(rule, SourceStatus.State.UNSUPPORTED, SourceStatus.Reason.OUT_OF_RANGE,
                    raw, version, null);
        }
        for (String probe : rule.probes()) {
            if (!env.hasClassFile(rule.modId(), probe)) {
                return new SourceStatus(rule, SourceStatus.State.UNSUPPORTED, SourceStatus.Reason.PROBE_MISSING,
                        raw, version, null);
            }
        }
        return new SourceStatus(rule, SourceStatus.State.ENABLED, SourceStatus.Reason.NONE,
                raw, version, rule.tierOf(version));
    }
}
