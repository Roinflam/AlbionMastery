package com.flameforge.albionmastery.baseline;

import com.flameforge.albionmastery.AlbionMastery;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 拆模块前后对照用的基准导出，只在开发运行里存在（forge 的 baseline 源码集，不进发布 jar）。
 * 带 -Dalbionmastery.baseline=<目录> 起专用服，起服完成后导出全部基准再停服：
 * {@code gradle :forge:runServer -PamBaseline=<绝对路径>}。
 */
@Mod.EventBusSubscriber(modid = AlbionMastery.MOD_ID)
public final class BaselineHook {

    static final String OWN = "com.flameforge.albionmastery.";
    static final String SELF = OWN + "baseline.";

    private BaselineHook() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        String dir = System.getProperty(AlbionMastery.MOD_ID + ".baseline");
        if (dir == null || dir.isBlank()) {
            return;
        }
        MinecraftServer server = event.getServer();
        Path out = Path.of(dir);
        List<String> summary = new ArrayList<>();
        run(summary, out, "listeners.txt", BaselineListeners::export);
        run(summary, out, "packets.txt", () -> BaselinePackets.export(server, out.resolve("packets")));
        run(summary, out, "playerdata.snbt", () -> BaselineData.export(server, out));
        run(summary, out, "resolve.txt", () -> BaselineDamage.resolveTable(server));
        run(summary, out, "damage.txt", () -> BaselineDamage.damageTable(server));
        // 审计会强制加载全部 Mixin 目标类，放在最后，免得前面几项受加载次序影响
        run(summary, out, "mixins.txt", BaselineMixins::export);
        run(summary, out, "resolve-split.txt", () -> BaselineDamage.resolveSplitTable(server));
        run(summary, out, "damage-ext.txt", () -> BaselineDamage.damageExtTable(server));
        run(summary, out, "verdict.txt", BaselineDamage::verdictTable);
        // 会往来源表里补登 Spell Engine（开发环境没装它），必须排在其余各表之后
        run(summary, out, "damage-se.txt", () -> BaselineSpellEngine.table(server));
        try {
            Files.write(out.resolve("summary.txt"), summary, StandardCharsets.UTF_8);
        } catch (IOException e) {
            AlbionMastery.LOGGER.error("[baseline] summary", e);
        }
        AlbionMastery.LOGGER.info("[baseline] done -> {}", out.toAbsolutePath());
        server.halt(false);
    }

    interface Export {
        List<String> lines() throws Exception;
    }

    private static void run(List<String> summary, Path out, String name, Export export) {
        try {
            List<String> lines = export.lines();
            Files.createDirectories(out);
            Files.write(out.resolve(name), lines, StandardCharsets.UTF_8);
            summary.add(name + " " + lines.size() + " lines");
        } catch (Throwable t) {
            StringWriter sw = new StringWriter();
            t.printStackTrace(new PrintWriter(sw));
            summary.add(name + " FAILED " + t);
            summary.add(sw.toString());
            AlbionMastery.LOGGER.error("[baseline] {} failed", name, t);
        }
    }
}
