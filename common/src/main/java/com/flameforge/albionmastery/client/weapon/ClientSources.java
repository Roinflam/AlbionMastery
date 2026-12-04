package com.flameforge.albionmastery.client.weapon;

import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.ClientSourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * 客户端的来源表：原版近战、弓弩两个一直在，其余由各来源在构造阶段登记的工厂第一次取用时创建。
 * 只有 NeoForge 才有的来源，工厂方法在 neoforge 模块的 {@code ClientSourceFactories}。
 */
public final class ClientSources {

    @Nullable
    private static List<ClientSourceAdapter> all;

    private ClientSources() {
    }

    public static synchronized List<ClientSourceAdapter> all() {
        if (all == null) {
            List<ClientSourceAdapter> list = new ArrayList<>();
            list.add(simple(WeaponKeys.PROVIDER_VANILLA_MELEE, 900, VanillaMeleeProvider.INSTANCE));
            list.add(simple(WeaponKeys.PROVIDER_BOW, 1000, BowProvider.INSTANCE));
            list.add(simple(WeaponKeys.PROVIDER_ARMOR, 1100, ArmorProvider.INSTANCE));
            for (Supplier<? extends ClientSourceAdapter> factory : SourceRegistry.clientFactories()) {
                list.add(factory.get());
            }
            list.sort(Comparator.comparingInt(ClientSourceAdapter::clientOrder));
            all = List.copyOf(list);
        }
        return all;
    }

    public static void tickAll() {
        for (ClientSourceAdapter adapter : all()) {
            adapter.clientTick();
        }
    }

    public static void clearAll() {
        for (ClientSourceAdapter adapter : all()) {
            adapter.clientClear();
        }
    }

    public static ClientSourceAdapter simple(String providerId, int order, IWeaponProvider provider) {
        return new Simple(providerId, order, provider);
    }

    public static class Simple implements ClientSourceAdapter {
        private final String providerId;
        private final int order;
        private final IWeaponProvider provider;

        public Simple(String providerId, int order, IWeaponProvider provider) {
            this.providerId = providerId;
            this.order = order;
            this.provider = provider;
        }

        @Override
        public String providerId() {
            return providerId;
        }

        @Override
        public int clientOrder() {
            return order;
        }

        @Override
        public IWeaponProvider provider() {
            return provider;
        }
    }
}
