package com.flameforge.albionmastery.compat.spellengine;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** 每个玩家最近一次施放的法术，击杀经验按它发。只在服务端主线程用。 */
public final class SpellEngineCasts {

    // 和铁魔法附属法术认法术的窗口一样长（30 秒）
    static final int RECENT_CAST_TICKS = 600;

    private record Cast(ResolvedWeapon spell, int tick) {
    }

    private static final Map<ServerPlayer, Cast> LAST = Collections.synchronizedMap(new WeakHashMap<>());

    private SpellEngineCasts() {
    }

    public static void record(ServerPlayer player, ResolvedWeapon spell) {
        LAST.put(player, new Cast(spell, player.server.getTickCount()));
    }

    @Nullable
    public static ResolvedWeapon recent(ServerPlayer player) {
        Cast cast = LAST.get(player);
        if (cast == null || player.server.getTickCount() - cast.tick() > RECENT_CAST_TICKS) {
            return null;
        }
        return cast.spell();
    }
}
