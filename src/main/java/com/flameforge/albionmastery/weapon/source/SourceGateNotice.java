package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.AlbionMastery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 「装了但不支持」的来源：启动时日志各写一行，有管理员权限的玩家进服时在聊天栏提示一次。
 */
public final class SourceGateNotice {

    private static final Set<UUID> NOTIFIED = ConcurrentHashMap.newKeySet();

    private SourceGateNotice() {
    }

    public static void register() {
        logUnsupported();
        if (!SourceGate.unsupported().isEmpty()) {
            MinecraftForge.EVENT_BUS.addListener(SourceGateNotice::onLogin);
            MinecraftForge.EVENT_BUS.addListener(SourceGateNotice::onServerStopped);
        }
    }

    private static void logUnsupported() {
        for (SourceStatus status : SourceGate.unsupported()) {
            SourceRule rule = status.rule();
            switch (status.reason()) {
                case VERSION_UNREADABLE -> AlbionMastery.LOGGER.warn(
                        "{}（{}）的版本号 {} 无法识别，该来源不启用；支持的版本：{}",
                        rule.displayName(), rule.modId(), status.rawVersion(), rule.rangeText());
                case PROBE_MISSING -> AlbionMastery.LOGGER.warn(
                        "{}（{}）{} 不是受支持的发行版（缺少 {}），该来源不启用",
                        rule.displayName(), rule.modId(), status.rawVersion(), String.join(", ", rule.probes()));
                default -> AlbionMastery.LOGGER.warn(
                        "{}（{}）{} 不在支持范围内，该来源不启用；支持的版本：{}",
                        rule.displayName(), rule.modId(), status.rawVersion(), rule.rangeText());
            }
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.hasPermissions(2)) {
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
        if (rule.min() != null && rule.maxExclusive() != null) {
            return Component.translatableWithFallback("albionmastery.source_gate.range.between",
                    "%s up to, but not including, %s", rule.min().toString(), rule.maxExclusive().toString());
        }
        if (rule.min() != null) {
            return Component.translatableWithFallback("albionmastery.source_gate.range.at_least",
                    "%s or later", rule.min().toString());
        }
        if (rule.maxExclusive() != null) {
            return Component.translatableWithFallback("albionmastery.source_gate.range.below",
                    "earlier than %s", rule.maxExclusive().toString());
        }
        return Component.translatableWithFallback("albionmastery.source_gate.range.any", "any version");
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        NOTIFIED.clear();
    }
}
