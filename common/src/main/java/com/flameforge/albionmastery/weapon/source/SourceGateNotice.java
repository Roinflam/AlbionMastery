package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.AmMod;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 「装了但不支持」的来源：启动时日志各写一行，有管理员权限的玩家进服时在聊天栏提示一次。
 * 平台在玩家登录时调 {@link #onLogin}、停服后调 {@link #clear}。
 */
public final class SourceGateNotice {

    private static final Set<UUID> NOTIFIED = ConcurrentHashMap.newKeySet();

    private SourceGateNotice() {
    }

    /**
     * 启动日志。返回有没有「装了但不支持」的来源，没有的话平台不用挂登录提示。
     */
    public static boolean logUnsupported() {
        List<SourceStatus> unsupported = SourceGate.unsupported();
        String platform = SourceGate.platform();
        for (SourceStatus status : unsupported) {
            SourceRule rule = status.rule();
            switch (status.reason()) {
                case VERSION_UNREADABLE -> AmMod.LOGGER.warn(
                        "{}（{}）的版本号 {} 无法识别，该来源不启用；支持的版本：{}",
                        rule.displayName(), rule.modId(), status.rawVersion(), rule.rangeText(platform));
                case PROBE_MISSING -> AmMod.LOGGER.warn(
                        "{}（{}）{} 不是受支持的发行版（缺少 {}），该来源不启用",
                        rule.displayName(), rule.modId(), status.rawVersion(), String.join(", ", rule.probes()));
                default -> AmMod.LOGGER.warn(
                        "{}（{}）{} 不在支持范围内，该来源不启用；支持的版本：{}",
                        rule.displayName(), rule.modId(), status.rawVersion(), rule.rangeText(platform));
            }
        }
        return !unsupported.isEmpty();
    }

    public static void onLogin(ServerPlayer player) {
        if (!player.hasPermissions(2)) {
            return;
        }
        if (!NOTIFIED.add(player.getUUID())) {
            return;
        }
        List<SourceStatus> unsupported = SourceGate.unsupported();
        if (unsupported.isEmpty()) {
            return;
        }
        player.sendSystemMessage(Component.translatableWithFallback("albionmastery.source_gate.notice.header",
                "Albion Mastery: the installed versions of the following mods are not supported, "
                        + "so their mastery sources are disabled.").withStyle(ChatFormatting.GOLD));
        for (SourceStatus status : unsupported) {
            player.sendSystemMessage(line(status).withStyle(ChatFormatting.GRAY));
        }
    }

    public static void clear() {
        NOTIFIED.clear();
    }

    private static MutableComponent line(SourceStatus status) {
        SourceRule rule = status.rule();
        String name = rule.displayName();
        String version = String.valueOf(status.rawVersion());
        return switch (status.reason()) {
            case VERSION_UNREADABLE -> Component.translatableWithFallback(
                    "albionmastery.source_gate.notice.unreadable",
                    "%s: version %s could not be recognized", name, version);
            case PROBE_MISSING -> Component.translatableWithFallback(
                    "albionmastery.source_gate.notice.foreign",
                    "%s: version %s is not a supported release", name, version);
            default -> Component.translatableWithFallback(
                    "albionmastery.source_gate.notice.range",
                    "%s: version %s is installed; supported: %s", name, version, rangeComponent(rule));
        };
    }

    private static Component rangeComponent(SourceRule rule) {
        String platform = SourceGate.platform();
        SourceVersion min = rule.min(platform);
        SourceVersion max = rule.maxExclusive(platform);
        if (min != null && max != null) {
            return Component.translatableWithFallback("albionmastery.source_gate.range.between",
                    "%s up to, but not including, %s", min.toString(), max.toString());
        }
        if (min != null) {
            return Component.translatableWithFallback("albionmastery.source_gate.range.at_least",
                    "%s or later", min.toString());
        }
        if (max != null) {
            return Component.translatableWithFallback("albionmastery.source_gate.range.below",
                    "earlier than %s", max.toString());
        }
        return Component.translatableWithFallback("albionmastery.source_gate.range.any", "any version");
    }
}
