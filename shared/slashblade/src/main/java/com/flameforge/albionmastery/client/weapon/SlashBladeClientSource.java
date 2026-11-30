package com.flameforge.albionmastery.client.weapon;

import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.ClientSourceAdapter;

/** 拔刀剑的客户端清单。登记处只引用 {@link #create}，专用服上不会加载到客户端的类。 */
public final class SlashBladeClientSource {

    private SlashBladeClientSource() {
    }

    public static ClientSourceAdapter create() {
        return ClientSources.simple(WeaponKeys.PROVIDER_SLASHBLADE, 400, SlashBladeProvider.INSTANCE);
    }
}
