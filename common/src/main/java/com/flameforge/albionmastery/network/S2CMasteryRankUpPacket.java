package com.flameforge.albionmastery.network;

import com.flameforge.albionmastery.AMIds;
import com.flameforge.albionmastery.mastery.rank.MasteryRank;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import javax.annotation.Nullable;

// 段位经验不在包里，客户端从自己的专精缓存现算，所以这个包要紧跟在同步包后面发
public class S2CMasteryRankUpPacket implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<S2CMasteryRankUpPacket> TYPE =
            new CustomPacketPayload.Type<>(AMIds.of("rank_up"));

    private final int oldRank;
    private final int newRank;
    private final boolean initial;

    public S2CMasteryRankUpPacket(int oldRank, int newRank, boolean initial) {
        this.oldRank = oldRank;
        this.newRank = newRank;
        this.initial = initial;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(this.oldRank);
        buf.writeVarInt(this.newRank);
        buf.writeBoolean(this.initial);
    }

    public static S2CMasteryRankUpPacket decode(FriendlyByteBuf buf) {
        int oldRank = Math.max(0, Math.min(MasteryRank.MAX_RANK, buf.readVarInt()));
        int newRank = Math.max(0, Math.min(MasteryRank.MAX_RANK, buf.readVarInt()));
        boolean initial = buf.readBoolean();
        return new S2CMasteryRankUpPacket(oldRank, newRank, initial);
    }

    // 由客户端入口登记，专用服务端上一直是 null
    @FunctionalInterface
    public interface Receiver {
        void accept(int oldRank, int newRank, boolean initial);
    }

    @Nullable
    private static volatile Receiver receiver;

    public static void setReceiver(@Nullable Receiver value) {
        receiver = value;
    }

    public static void handle(S2CMasteryRankUpPacket packet) {
        Receiver target = receiver;
        if (target != null) {
            target.accept(packet.oldRank, packet.newRank, packet.initial);
        }
    }

    @Override
    public CustomPacketPayload.Type<S2CMasteryRankUpPacket> type() {
        return TYPE;
    }
}
