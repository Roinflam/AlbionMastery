package com.flameforge.albionmastery.compat.pointblank.client;

import com.flameforge.albionmastery.client.weapon.ClientSources;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.ClientSourceAdapter;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

/** 只在客户端加载。 */
public final class PointBlankClient {

    // 专精界面里排在 TACZ 枪械后面
    private static final int CLIENT_ORDER = 150;

    private PointBlankClient() {
    }

    public static ClientSourceAdapter source() {
        return ClientSources.simple(WeaponKeys.PROVIDER_POINTBLANK_GUN, CLIENT_ORDER, PointBlankGunProvider.INSTANCE);
    }

    /** 本机玩家；单人游戏里服务端线程也会走到这些 Mixin，那时不能拿本机玩家去算。 */
    @Nullable
    public static Player localPlayer() {
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.isSameThread() ? mc.player : null;
    }
}
