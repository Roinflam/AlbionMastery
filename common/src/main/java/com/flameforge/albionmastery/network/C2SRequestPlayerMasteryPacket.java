package com.flameforge.albionmastery.network;

import com.flameforge.albionmastery.AMIds;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.leaderboard.MasteryLeaderboard;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import javax.annotation.Nullable;
import java.util.UUID;

public class C2SRequestPlayerMasteryPacket implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<C2SRequestPlayerMasteryPacket> TYPE =
            new CustomPacketPayload.Type<>(AMIds.of("request_player_mastery"));

    private final UUID target;

    public C2SRequestPlayerMasteryPacket(UUID target) {
        this.target = target;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(this.target);
    }

    public static C2SRequestPlayerMasteryPacket decode(FriendlyByteBuf buf) {
        return new C2SRequestPlayerMasteryPacket(buf.readUUID());
    }

    public static void handle(C2SRequestPlayerMasteryPacket packet, @Nullable ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (!MasteryConfig.COMMON.leaderboardEnable.get()) {
            // 排行榜没开就不该有人发这个包，多半是客户端版本不一致，当没找到处理
            NetworkHandler.sendTo(player, S2CPlayerMasteryPacket.notFound(packet.target));
            return;
        }
        MinecraftServer server = player.serverLevel().getServer();
        MasteryLeaderboard board = MasteryLeaderboard.get(server);
        long cooldownMs = MasteryConfig.COMMON.leaderboardRequestCooldownSeconds.get() * 1000L;
        if (!board.tryAcquireRequest(player.getUUID(), MasteryLeaderboard.REQUEST_PLAYER, cooldownMs)) {
            // 服务端的冷却可以配得比客户端长，被拒时得回一声，不然客户端会一直显示「读取中」直到超时
            NetworkHandler.sendTo(player, S2CPlayerMasteryPacket.tooFast(packet.target));
            return;
        }
        CompoundTag data = board.dataOf(server, packet.target);
        String name = board.nameOf(server, packet.target);
        if (data == null || name == null) {
            NetworkHandler.sendTo(player, S2CPlayerMasteryPacket.notFound(packet.target));
            return;
        }
        // 学习点是管理员给某个人单独设的倍率，不是他练出来的东西，别给别人看
        data.remove("Study");
        for (S2CPlayerMasteryPacket chunk : S2CPlayerMasteryPacket.of(packet.target, name, data)) {
            NetworkHandler.sendTo(player, chunk);
        }
    }

    @Override
    public CustomPacketPayload.Type<C2SRequestPlayerMasteryPacket> type() {
        return TYPE;
    }
}
