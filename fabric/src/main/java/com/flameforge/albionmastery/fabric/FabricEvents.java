package com.flameforge.albionmastery.fabric;

import com.flameforge.albionmastery.entry.AmEntry;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.platform.fabric.FabricConfigBackups;
import com.flameforge.albionmastery.platform.fabric.FabricPlatformData;
import com.flameforge.albionmastery.weapon.source.SourceGateNotice;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.S2CPlayChannelEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/**
 * Fabric API 回调到 {@link AmEntry} 的转调。伤害、死亡、掉经验、箭进世界、拉弓、用物品这些
 * Fabric API 没有对应时机的，在 {@code mixin.fabric} 的注入里。
 */
public final class FabricEvents {

    private FabricEvents() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            AmEntry.onServerTickEnd(server);
            FabricPlayerJoin.onServerTick(server);
            FabricConfigBackups.serverTick();
        });
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
                AmEntry.onAllowDeath(entity, source));
        ServerEntityEvents.EQUIPMENT_CHANGE.register((entity, slot, previous, current) ->
                AmEntry.onEquipmentChange(entity, slot));

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            FabricPlayerJoin.onJoin(handler.player);
            SourceGateNotice.onLogin(handler.player);
            FabricConfigBackups.playerJoin(handler.player);
        });
        S2CPlayChannelEvents.REGISTER.register((handler, sender, server, channels) ->
                FabricPlayerJoin.onChannelsRegistered(server, handler.player, channels));
        // DISCONNECT 在玩家移出玩家表之前，和 Forge 的登出事件同一时机
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            FabricPlayerJoin.onDisconnect(handler.player);
            AmEntry.onPlayerLogout(handler.player);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> AmEntry.onPlayerRespawn(newPlayer));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) ->
                AmEntry.onPlayerChangedDimension(player));
        // NeoForge 上由附件的 copyOnDeath 整份复制，走 copyFrom（写出再读回会丢瞬态标记、不重算等级）。
        // 这时旧玩家已经移除了，复制期间要让它的数据读得到
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) ->
                FabricPlatformData.whileCopying(oldPlayer, () -> {
                    MasteryData oldData = MasteryHelper.get(oldPlayer);
                    MasteryData newData = MasteryHelper.get(newPlayer);
                    if (oldData != null && newData != null) {
                        newData.copyFrom(oldData);
                    }
                }));

        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                AmEntry.onRegisterCommands(dispatcher));
        ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) -> {
            if (joined) {
                AmEntry.onDatapackSync(player);
            }
        });
        // Forge 只在重载成功、给全体同步时发一次 player 为空的事件
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
            if (success) {
                AmEntry.onDatapackSync(null);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> AmEntry.onServerStopping());
        ServerLifecycleEvents.SERVER_STARTED.register(FabricConfigBackups::serverStarted);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            AmEntry.onServerStopped();
            FabricPlayerJoin.clear();
            SourceGateNotice.clear();
            FabricConfigBackups.serverStopped();
        });
    }
}
