package com.flameforge.albionmastery.baseline;

import com.flameforge.albionmastery.AlbionMastery;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.neoforged.fml.ModList;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Mixin 注入基准：先 {@code audit()} 把全部目标类强制加载一遍，再读 {@code -Dmixin.debug.export=true}
 * 导出的变换后的类，找出本模组合并进去的成员（带 {@code @MixinMerged}），数每个成员在目标类里被调用几处。
 * 成员名里 Mixin 加的序号（{@code $zza000$} 这种）随应用先后变，统一换成 {@code $#$}。
 * 专用服上客户端的目标类加载不了，客户端 Mixin 不在表里。
 */
final class BaselineMixins {

    private static final String MERGED = "Lorg/spongepowered/asm/mixin/transformer/meta/MixinMerged;";
    private static final Pattern UNIQUE = Pattern.compile("\\$[a-z]{3}\\d{3}\\$");
    // MixinExtras 给 lambda 这类合并成员加的会话前缀（md37f08f$）每次启动都不一样
    private static final Pattern SESSION = Pattern.compile("^md[0-9a-f]{6}\\$");

    private BaselineMixins() {
    }

    static List<String> export() throws IOException {
        AlbionMastery.LOGGER.info("[baseline] mixin audit begin");
        MixinEnvironment.getCurrentEnvironment().audit();
        AlbionMastery.LOGGER.info("[baseline] mixin audit end");

        Map<String, String> declared = declaredMixins();
        Map<String, Set<String>> applied = new TreeMap<>();
        List<String> rows = new ArrayList<>();
        Path classes = Path.of(".mixin.out", "class");
        if (Files.isDirectory(classes)) {
            List<Path> files;
            try (Stream<Path> s = Files.walk(classes)) {
                files = s.filter(p -> p.toString().endsWith(".class")).sorted().toList();
            }
            for (Path file : files) {
                ClassNode cn = new ClassNode();
                new ClassReader(Files.readAllBytes(file)).accept(cn, ClassReader.SKIP_FRAMES);
                Map<String, String> merged = new TreeMap<>();
                for (MethodNode m : cn.methods) {
                    String mixin = mergedFrom(m);
                    if (mixin != null && mixin.startsWith(BaselineHook.OWN)) {
                        merged.put(m.name + m.desc, mixin);
                    }
                }
                if (merged.isEmpty()) {
                    continue;
                }
                Map<String, Integer> calls = new TreeMap<>();
                for (MethodNode m : cn.methods) {
                    for (AbstractInsnNode insn : m.instructions) {
                        if (insn instanceof MethodInsnNode mi && mi.owner.equals(cn.name)
                                && merged.containsKey(mi.name + mi.desc)) {
                            calls.merge(mi.name + mi.desc, 1, Integer::sum);
                        }
                    }
                }
                String target = cn.name.replace('/', '.');
                List<String> local = new ArrayList<>();
                merged.forEach((member, mixin) -> {
                    applied.computeIfAbsent(mixin, k -> new TreeSet<>()).add(target);
                    local.add(target + " | " + mixin.substring(BaselineHook.OWN.length()) + " | "
                            + SESSION.matcher(UNIQUE.matcher(member).replaceAll("\\$#\\$")).replaceAll("md#\\$")
                            + " | calls=" + calls.getOrDefault(member, 0));
                });
                local.sort(null);
                rows.addAll(local);
            }
        }

        List<String> out = new ArrayList<>();
        out.add("# declared mixins (config | side | class | applied to)");
        declared.forEach((mixin, where) -> out.add(where + " | " + mixin.substring(BaselineHook.OWN.length()) + " | "
                + (applied.containsKey(mixin) ? String.join(", ", applied.get(mixin)) : "NOT APPLIED")));
        out.add("# merged members (target | mixin | member | call sites in target)");
        out.addAll(rows);
        return out;
    }

    private static String mergedFrom(MethodNode m) {
        for (List<AnnotationNode> list : new List[]{m.visibleAnnotations, m.invisibleAnnotations}) {
            if (list == null) {
                continue;
            }
            for (AnnotationNode a : list) {
                if (MERGED.equals(a.desc) && a.values != null) {
                    for (int i = 0; i + 1 < a.values.size(); i += 2) {
                        if ("mixin".equals(a.values.get(i))) {
                            return String.valueOf(a.values.get(i + 1));
                        }
                    }
                }
            }
        }
        return null;
    }

    /** 本模组 jar 根目录下每份 *.mixins.json 里登记的 Mixin，值是「配置 | 哪一侧」。 */
    private static Map<String, String> declaredMixins() throws IOException {
        Path toml = ModList.get().getModFileById(AlbionMastery.MOD_ID).getFile().findResource("META-INF", "neoforge.mods.toml");
        Path root = toml.getParent().getParent();
        Map<String, String> out = new TreeMap<>();
        List<Path> configs;
        try (Stream<Path> s = Files.list(root)) {
            configs = s.filter(p -> p.getFileName().toString().endsWith(".mixins.json")).sorted().toList();
        }
        for (Path cfg : configs) {
            JsonObject json = JsonParser.parseString(Files.readString(cfg, StandardCharsets.UTF_8)).getAsJsonObject();
            String pkg = json.get("package").getAsString();
            for (String side : new String[]{"mixins", "server", "client"}) {
                JsonElement el = json.get(side);
                if (el instanceof JsonArray arr) {
                    for (JsonElement e : arr) {
                        out.put(pkg + "." + e.getAsString(), cfg.getFileName() + " | " + side);
                    }
                }
            }
        }
        return out;
    }
}
