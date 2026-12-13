package com.flameforge.albionmastery.weapon;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;

// 罗盘界面用客户端那份清单（带图标和翻译好的名字），服务端拿不到；
// 管理指令要「全部满级」「拿一把」，得知道服务端认得哪些武器、怎么造出物品，所以另有这份
public final class WeaponCatalog {

    // 补全指令每敲一个字都要查一次，而枪包、数据包重载一局没几次，所以缓存得久一点
    private static final long CACHE_MS = 600_000L;

    private static List<Entry> entries = List.of();
    private static Map<String, Entry> byKey = Map.of();
    private static long builtAt;
    @Nullable
    private static MinecraftServer builtFor;

    private WeaponCatalog() {
    }

    public record Entry(ResolvedWeapon weapon, Supplier<List<ItemStack>> items) {

        // 造失败（附属模组的物品构造抛异常之类）返回空表，不往外抛
        public List<ItemStack> createItems() {
            try {
                List<ItemStack> created = this.items.get();
                List<ItemStack> result = new ArrayList<>(created.size());
                for (ItemStack stack : created) {
                    if (stack != null && !stack.isEmpty()) {
                        result.add(stack);
                    }
                }
                return result;
            } catch (Exception exception) {
                AmMod.LOGGER.warn("构建武器物品失败: {}", this.weapon.weaponKey(), exception);
                return List.of();
            }
        }
    }

    public static synchronized List<Entry> all(MinecraftServer server) {
        ensure(server);
        return entries;
    }

    public static synchronized List<Entry> ofSource(MinecraftServer server, String providerId) {
        ensure(server);
        List<Entry> result = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.weapon().providerId().equals(providerId)) {
                result.add(entry);
            }
        }
        return result;
    }

    @Nullable
    public static synchronized Entry byKey(MinecraftServer server, String weaponKey) {
        ensure(server);
        return byKey.get(weaponKey);
    }

    // 数据包重载、枪包重载之后要调
    public static synchronized void invalidate() {
        builtFor = null;
        entries = List.of();
        byKey = Map.of();
    }

    private static void ensure(MinecraftServer server) {
        long now = System.currentTimeMillis();
        if (server == builtFor && now - builtAt < CACHE_MS) {
            return;
        }
        boolean split = MasteryConfig.serverSnapshot().splitMeleeByPack;
        List<Entry> out = new ArrayList<>();
        // 每个来源单独兜一层异常：一个附属的注册表坏了，不该拖得别的来源也列不出来
        for (SourceAdapter adapter : SourceRegistry.adapters()) {
            collect(adapter.catalogName(), () -> adapter.catalog(server, split, out));
        }
        collect("vanilla", () -> collectItems(out, split));

        // 同一个键只留第一条：解析顺序和战斗里一致，先认走的算数
        Map<String, Entry> keyed = new LinkedHashMap<>();
        for (Entry entry : out) {
            keyed.putIfAbsent(entry.weapon().weaponKey(), entry);
        }
        entries = Collections.unmodifiableList(new ArrayList<>(keyed.values()));
        byKey = Collections.unmodifiableMap(keyed);
        builtFor = server;
        builtAt = now;
    }

    private static void collect(String name, Runnable action) {
        try {
            action.run();
        } catch (Exception | LinkageError exception) {
            AmMod.LOGGER.warn("列出 {} 的武器失败", name, exception);
        }
    }

    // 拔刀剑的刀、刀包的刀虽然也是 SwordItem，但解析器会先把它们认走，不会混进来
    private static void collectItems(List<Entry> out, boolean split) {
        // 按注册编号顺序遍历：遍历序号就是专精界面里的武器排列，必须每次启动都一样。
        // 不用 entrySet()，那是 HashMap 的视图，顺序每次启动都可能不同
        for (Item item : Platform.get().items()) {
            ItemStack stack = new ItemStack(item);
            if (stack.isEmpty()) {
                continue;
            }
            ResolvedWeapon resolved = WeaponResolver.resolve(stack, split);
            if (resolved == null) {
                continue;
            }
            SourceAdapter adapter = SourceRegistry.get(resolved.providerId());
            if (adapter == null || !adapter.catalogFromItems()) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.equals(resolved.weaponId())) {
                continue;
            }
            out.add(new Entry(resolved, () -> List.of(adapter.catalogStack(item))));
        }
    }
}
