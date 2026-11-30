package com.flameforge.albionmastery.fabric;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.entry.AmEntry;
import com.flameforge.albionmastery.event.CommonEventHandler;
import com.flameforge.albionmastery.network.S2CSyncMasteryPacket;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 登录处理推到客户端登记了本模组频道之后。Fabric 上玩家加入时客户端的频道登记包多半还没到，
 * 这时做全量同步，段位评定、晋升动画这些包会赶在客户端准备好之前发出去。
 */
final class FabricPlayerJoin {

    // 正常几刻之内就到；过了还没到也照常登录，同步包不靠登记也送得到
    private static final int TIMEOUT_TICKS = 200;

    private static final Map<UUID, Integer> PENDING = new HashMap<>();
    private static int tick;

    private FabricPlayerJoin() {
    }

    static void onJoin(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, S2CSyncMasteryPacket.TYPE)) {
            AmEntry.onPlayerLogin(player);
            return;
        }
        // 存档整理只改数据，不等频道：等待期间每刻的增量冲刷会先按整理前的数据做全量同步
        CommonEventHandler.runLoginTasks(player);
        PENDING.put(player.getUUID(), tick + TIMEOUT_TICKS);
    }

    /** 频道登记包在网络线程上处理，这里排回主线程，排在加入那一步之后。 */
    static void onChannelsRegistered(MinecraftServer server, ServerPlayer player, List<ResourceLocation> channels) {
        if (!channels.contains(S2CSyncMasteryPacket.TYPE.id())) {
            return;
        }
        server.execute(() -> {
            if (PENDING.remove(player.getUUID()) != null) {
                login(server, player.getUUID());
            }
        });
    }

    static void onDisconnect(ServerPlayer player) {
        PENDING.remove(player.getUUID());
    }

    static void onServerTick(MinecraftServer server) {
        tick++;
        if (PENDING.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Integer>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> entry = it.next();
            if (tick - entry.getValue() < 0) {
                continue;
            }
            it.remove();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null) {
                AmMod.LOGGER.warn("{} 的客户端在 {} 刻内没有登记本模组的网络频道，照常进行登录同步",
                        player.getGameProfile().getName(), TIMEOUT_TICKS);
                AmEntry.onPlayerLogin(player);
            }
        }
    }

    // 等待期间可能重生过，取玩家表里现在的那个实体
    private static void login(MinecraftServer server, UUID id) {
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player != null && !player.hasDisconnected()) {
            AmEntry.onPlayerLogin(player);
        }
    }

    static void clear() {
        PENDING.clear();
    }
}
