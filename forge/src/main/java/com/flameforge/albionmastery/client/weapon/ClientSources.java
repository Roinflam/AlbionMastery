package com.flameforge.albionmastery.client.weapon;

import com.flameforge.albionmastery.client.ReloadAnimSync;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.compat.ArsNouveauSupport;
import com.flameforge.albionmastery.weapon.compat.IronsSpellsSupport;
import com.flameforge.albionmastery.weapon.source.ClientSourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * 客户端的来源表：原版近战、弓弩两个一直在，其余由各来源在构造阶段登记的工厂第一次取用时创建。
 * 各来源的工厂方法也放这里，登记处只引用方法，专用服上不会加载到客户端的类。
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

    public static ClientSourceAdapter tacz() {
        return new Simple(WeaponKeys.PROVIDER_TACZ_GUN, 100, TaczGunProvider.INSTANCE) {
            @Override
            public void clientTick() {
                ReloadAnimSync.tick();
            }

            @Override
            public void clientClear() {
                ReloadAnimSync.clear();
            }
        };
    }

    public static ClientSourceAdapter ironsArtifice() {
        return simple(WeaponKeys.PROVIDER_IRONS_ARTIFICE, 200, IronsArtificeProvider.INSTANCE);
    }

    public static ClientSourceAdapter lrTactical() {
        return simple(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, 300, LrTacticalMeleeProvider.INSTANCE);
    }

    public static ClientSourceAdapter slashBlade() {
        return simple(WeaponKeys.PROVIDER_SLASHBLADE, 400, SlashBladeProvider.INSTANCE);
    }

    public static ClientSourceAdapter ironsSpells() {
        return new Simple(WeaponKeys.PROVIDER_IRONS_SPELLS, 500, IronsSpellsProvider.INSTANCE) {
            @Nullable
            @Override
            public List<ResolvedWeapon> tooltipParts(ItemStack stack) {
                return IronsSpellsSupport.isContainer(stack) ? IronsSpellsSupport.resolveAll(stack) : null;
            }
        };
    }

    public static ClientSourceAdapter arsNouveau() {
        return new Simple(WeaponKeys.PROVIDER_ARS_NOUVEAU, 600, ArsNouveauProvider.INSTANCE) {
            @Nullable
            @Override
            public List<ResolvedWeapon> tooltipParts(ItemStack stack) {
                return ArsNouveauSupport.isCaster(stack) ? ArsNouveauSupport.resolveAll(stack) : null;
            }

            @Override
            public boolean tooltipPartsAreGlyphs() {
                return true;
            }
        };
    }

    public static ClientSourceAdapter sweetMagic() {
        return simple(WeaponKeys.PROVIDER_SWEETMAGIC, 700, SweetMagicProvider.INSTANCE);
    }

    public static ClientSourceAdapter tinkers() {
        return simple(WeaponKeys.PROVIDER_TCONSTRUCT, 800, TinkersProvider.INSTANCE);
    }

    private static ClientSourceAdapter simple(String providerId, int order, IWeaponProvider provider) {
        return new Simple(providerId, order, provider);
    }

    private static class Simple implements ClientSourceAdapter {
        private final String providerId;
        private final int order;
        private final IWeaponProvider provider;

        Simple(String providerId, int order, IWeaponProvider provider) {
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
