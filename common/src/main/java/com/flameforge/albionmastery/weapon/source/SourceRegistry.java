package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.weapon.compat.ArmorSourceAdapter;
import com.flameforge.albionmastery.weapon.compat.BowSourceAdapter;
import com.flameforge.albionmastery.weapon.compat.VanillaMeleeSourceAdapter;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 武器来源登记表。各来源在模组构造阶段、过了闸门之后登记；原版近战和弓弩只用原版类，一直在表里。
 * 登记只在构造阶段发生，之后只读。
 */
public final class SourceRegistry {

    private static final Map<String, SourceAdapter> BY_ID = new LinkedHashMap<>();
    private static List<SourceAdapter> byOrder = List.of();
    private static List<SourceAdapter> byAttributeOrder = List.of();
    private static final List<Supplier<? extends ClientSourceAdapter>> CLIENT = new ArrayList<>();

    static {
        add(new VanillaMeleeSourceAdapter());
        add(new BowSourceAdapter());
        add(new ArmorSourceAdapter());
    }

    private SourceRegistry() {
    }

    public static synchronized void register(SourceAdapter adapter) {
        add(adapter);
    }

    /** 客户端部分单独登记，取用时才创建，专用服上不会碰到客户端的类。 */
    public static synchronized void registerClient(Supplier<? extends ClientSourceAdapter> factory) {
        CLIENT.add(factory);
    }

    private static void add(SourceAdapter adapter) {
        if (BY_ID.putIfAbsent(adapter.providerId(), adapter) != null) {
            throw new IllegalStateException("Source already registered: " + adapter.providerId());
        }
        List<SourceAdapter> all = new ArrayList<>(BY_ID.values());
        all.sort(Comparator.comparingInt(SourceAdapter::order));
        byOrder = List.copyOf(all);
        all.sort(Comparator.comparingInt(SourceAdapter::attributeOrder));
        byAttributeOrder = List.copyOf(all);
    }

    @Nullable
    public static SourceAdapter get(String providerId) {
        return BY_ID.get(providerId);
    }

    public static boolean isRegistered(String providerId) {
        return BY_ID.containsKey(providerId);
    }

    /** 按解析先后排好的全部来源。 */
    public static List<SourceAdapter> adapters() {
        return byOrder;
    }

    public static synchronized List<Supplier<? extends ClientSourceAdapter>> clientFactories() {
        return List.copyOf(CLIENT);
    }

    @Nullable
    static Attribution attribute(HitContext hit) {
        for (SourceAdapter adapter : byAttributeOrder) {
            Attribution attribution = adapter.attribute(hit);
            if (attribution != null) {
                return attribution;
            }
        }
        return null;
    }
}
