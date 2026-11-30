package com.flameforge.albionmastery.client.weapon;

import com.flameforge.albionmastery.client.ReloadAnimSync;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.compat.ArsNouveauSupport;
import com.flameforge.albionmastery.weapon.compat.IronsSpellsSupport;
import com.flameforge.albionmastery.weapon.source.ClientSourceAdapter;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 各来源客户端清单的工厂，登记处只引用方法，专用服上不会加载到客户端的类。
 */
public final class ClientSourceFactories {

    private ClientSourceFactories() {
    }

    public static ClientSourceAdapter tacz() {
        return new ClientSources.Simple(WeaponKeys.PROVIDER_TACZ_GUN, 100, TaczGunProvider.INSTANCE) {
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
        return ClientSources.simple(WeaponKeys.PROVIDER_IRONS_ARTIFICE, 200, IronsArtificeProvider.INSTANCE);
    }

    public static ClientSourceAdapter lrTactical() {
        return ClientSources.simple(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, 300, LrTacticalMeleeProvider.INSTANCE);
    }

    public static ClientSourceAdapter slashBlade() {
        return ClientSources.simple(WeaponKeys.PROVIDER_SLASHBLADE, 400, SlashBladeProvider.INSTANCE);
    }

    public static ClientSourceAdapter ironsSpells() {
        return new ClientSources.Simple(WeaponKeys.PROVIDER_IRONS_SPELLS, 500, IronsSpellsProvider.INSTANCE) {
            @Nullable
            @Override
            public List<ResolvedWeapon> tooltipParts(ItemStack stack) {
                return IronsSpellsSupport.isContainer(stack) ? IronsSpellsSupport.resolveAll(stack) : null;
            }
        };
    }

    public static ClientSourceAdapter arsNouveau() {
        return new ClientSources.Simple(WeaponKeys.PROVIDER_ARS_NOUVEAU, 600, ArsNouveauProvider.INSTANCE) {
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
        return ClientSources.simple(WeaponKeys.PROVIDER_SWEETMAGIC, 700, SweetMagicProvider.INSTANCE);
    }

    public static ClientSourceAdapter tinkers() {
        return ClientSources.simple(WeaponKeys.PROVIDER_TCONSTRUCT, 800, TinkersProvider.INSTANCE);
    }
}
