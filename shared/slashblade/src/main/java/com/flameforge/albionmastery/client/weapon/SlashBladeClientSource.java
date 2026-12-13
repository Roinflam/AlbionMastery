package com.flameforge.albionmastery.client.weapon;

import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.ClientSourceAdapter;

// 登记处只引用 create，专用服上不会加载到客户端的类
public final class SlashBladeClientSource {

    private SlashBladeClientSource() {
    }

    public static ClientSourceAdapter create() {
        return ClientSources.simple(WeaponKeys.PROVIDER_SLASHBLADE, 400, SlashBladeProvider.INSTANCE);
    }
}
