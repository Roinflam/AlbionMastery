package com.flameforge.albionmastery.client.weapon;

import com.flameforge.albionmastery.client.ReloadAnimSync;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.ClientSourceAdapter;

/** TACZ 的客户端清单。登记处只引用 {@link #create}，专用服上不会加载到客户端的类。 */
public final class TaczClientSource {

    private TaczClientSource() {
    }

    public static ClientSourceAdapter create() {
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
}
