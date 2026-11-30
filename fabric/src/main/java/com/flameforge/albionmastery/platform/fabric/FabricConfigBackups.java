package com.flameforge.albionmastery.platform.fabric;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.flameforge.albionmastery.AmMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * 内嵌的配置库读不了配置文件时会把整份改回默认值（个别值不合规格时只改这几个），改之前只留一份
 * {@code <文件名>-1.toml.bak}，日志里一行，别处看不出来。这里盯着本模组的这份备份：开服时和每隔几秒看一次，
 * 比上次看到的新，就拿备份和现在的文件逐项比，有值被改掉的记 WARN、告诉在线的管理员；没人在线时留着，管理员进服再说。
 */
public final class FabricConfigBackups {

    // 配置库的备份名：-1 最新，再备份时依次挪到 -2 … -5
    private static final String NEWEST = "-1.toml.bak";
    private static final int CHECK_TICKS = 100;
    private static final int MAX_KEYS_SHOWN = 6;
    private static final int MAX_NOTICES = 8;

    private static final Map<Path, String> SEEN = new HashMap<>();
    private static final List<Notice> NOTICES = new ArrayList<>();
    @Nullable
    private static MinecraftServer server;
    private static int ticks;

    private record Notice(Component text, Set<UUID> told) {
    }

    private FabricConfigBackups() {
    }

    /** 登记配置之前调：配置库登记时当场读文件，这一次读坏了留下的备份也要算新的。 */
    public static synchronized void snapshot() {
        SEEN.clear();
        for (Path bak : backups()) {
            String fp = fingerprint(bak);
            if (fp != null) {
                SEEN.put(bak, fp);
            }
        }
    }

    public static synchronized void serverStarted(MinecraftServer s) {
        server = s;
        ticks = 0;
        check();
    }

    public static synchronized void serverStopped() {
        server = null;
        NOTICES.clear();
    }

    public static void serverTick() {
        if (++ticks >= CHECK_TICKS) {
            ticks = 0;
            check();
        }
    }

    public static synchronized void playerJoin(ServerPlayer player) {
        if (NOTICES.isEmpty() || !player.hasPermissions(2)) {
            return;
        }
        for (Notice n : NOTICES) {
            if (n.told().add(player.getUUID())) {
                player.sendSystemMessage(n.text());
            }
        }
    }

    /** 主线程上调。 */
    public static synchronized void check() {
        for (Path bak : backups()) {
            String fp = fingerprint(bak);
            if (fp == null || fp.equals(SEEN.get(bak))) {
                continue;
            }
            SEEN.put(bak, fp);
            Component text = describe(bak);
            if (text == null) {
                continue;
            }
            Notice n = new Notice(text, new HashSet<>());
            if (NOTICES.size() >= MAX_NOTICES) {
                NOTICES.remove(0);
            }
            NOTICES.add(n);
            if (server != null) {
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    if (p.hasPermissions(2) && n.told().add(p.getUUID())) {
                        p.sendSystemMessage(text);
                    }
                }
            }
        }
    }

    @Nullable
    private static Component describe(Path bak) {
        String bakName = bak.getFileName().toString();
        String file = bakName.substring(0, bakName.length() - NEWEST.length()) + ".toml";
        String shown = shown(bak);
        Map<String, Object> before = read(bak);
        if (before == null) {
            AmMod.LOGGER.warn("配置文件 {} 无法解析，已被配置库整份改回默认设置；原文件备份为 {}", file, shown);
            return Component.translatableWithFallback("albionmastery.config.reset_whole",
                    "Albion Mastery: the config file %s could not be parsed and was reset to defaults "
                            + "by the config library. The previous file was kept as %s.", file, shown)
                    .withStyle(ChatFormatting.GOLD);
        }
        Map<String, Object> now = read(bak.resolveSibling(file));
        if (now == null) {
            return null;
        }
        List<String> lost = new ArrayList<>();
        for (Map.Entry<String, Object> e : before.entrySet()) {
            if (now.containsKey(e.getKey()) && !Objects.equals(e.getValue(), now.get(e.getKey()))) {
                lost.add(e.getKey());
            }
        }
        // 只补了缺的键（升级后多了新设置）时备份里的值都还在，不用告诉谁
        if (lost.isEmpty()) {
            AmMod.LOGGER.info("配置文件 {} 被配置库重写，原有设置都没有变（备份 {}）", file, shown);
            return null;
        }
        AmMod.LOGGER.warn("配置文件 {} 中有 {} 项设置被配置库改正：{}；原文件备份为 {}", file, lost.size(), lost, shown);
        String keys = String.join(", ", lost.subList(0, Math.min(lost.size(), MAX_KEYS_SHOWN)))
                + (lost.size() > MAX_KEYS_SHOWN ? ", ..." : "");
        return Component.translatableWithFallback("albionmastery.config.reset_values",
                "Albion Mastery: %2$s setting(s) in the config file %1$s were corrected by the config library: %3$s. "
                        + "The previous file was kept as %4$s.", file, lost.size(), keys, shown)
                .withStyle(ChatFormatting.GOLD);
    }

    /** 每个键的值，键是「节.键」；读不了返回 null。 */
    @Nullable
    private static Map<String, Object> read(Path toml) {
        try (Reader r = Files.newBufferedReader(toml, StandardCharsets.UTF_8)) {
            Map<String, Object> out = new LinkedHashMap<>();
            walk(TomlFormat.instance().createParser().parse(r), "", out);
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    private static void walk(UnmodifiableConfig c, String prefix, Map<String, Object> out) {
        for (UnmodifiableConfig.Entry e : c.entrySet()) {
            Object v = e.getValue();
            if (v instanceof UnmodifiableConfig sub) {
                walk(sub, prefix + e.getKey() + ".", out);
            } else {
                out.put(prefix + e.getKey(), v);
            }
        }
    }

    private static List<Path> backups() {
        List<Path> out = new ArrayList<>();
        Path dir = FabricLoader.getInstance().getConfigDir();
        if (!Files.isDirectory(dir)) {
            return out;
        }
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, AmMod.MOD_ID + "-*" + NEWEST)) {
            ds.forEach(out::add);
        } catch (IOException | RuntimeException e) {
            AmMod.LOGGER.debug("无法列出配置备份", e);
        }
        return out;
    }

    // 只看文件属性，每 100 刻不用读一遍文件。复制出来的备份保留原文件的修改时间（Windows 上建立时间还可能沿用
    // 刚挪走的同名旧文件的），但原文件每次被改写修改时间都会变，所以新备份三项里总有一项不同
    @Nullable
    private static String fingerprint(Path p) {
        try {
            BasicFileAttributes a = Files.readAttributes(p, BasicFileAttributes.class);
            return a.creationTime().toMillis() + ":" + a.lastModifiedTime().toMillis() + ":" + a.size();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static String shown(Path p) {
        Path game = FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize();
        Path abs = p.toAbsolutePath().normalize();
        Path rel = abs.startsWith(game) ? game.relativize(abs) : abs;
        return rel.toString().replace(File.separatorChar, '/');
    }
}
