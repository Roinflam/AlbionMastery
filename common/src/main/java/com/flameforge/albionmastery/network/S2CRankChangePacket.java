package com.flameforge.albionmastery.network;

import com.flameforge.albionmastery.AMIds;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;
import javax.annotation.Nullable;

// 不走聊天，客户端弹横幅；本人和旁观者的文案不同，由客户端按自己是不是 newcomer 来选
public class S2CRankChangePacket implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<S2CRankChangePacket> TYPE =
            new CustomPacketPayload.Type<>(AMIds.of("rank_change"));

    private static final int MAX_NAME = 48;

    private final UUID newcomer;
    private final String newcomerName;
    @Nullable
    private final String displacedName;
    private final int rank;

    public S2CRankChangePacket(UUID newcomer, String newcomerName, @Nullable String displacedName, int rank) {
        this.newcomer = newcomer;
        this.newcomerName = newcomerName;
        this.displacedName = displacedName;
        this.rank = rank;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(this.newcomer);
        buf.writeUtf(this.newcomerName, MAX_NAME);
        buf.writeBoolean(this.displacedName != null);
        if (this.displacedName != null) {
            buf.writeUtf(this.displacedName, MAX_NAME);
        }
        buf.writeVarInt(this.rank);
    }

    public static S2CRankChangePacket decode(FriendlyByteBuf buf) {
        UUID newcomer = buf.readUUID();
        String newcomerName = buf.readUtf(MAX_NAME);
        String displacedName = buf.readBoolean() ? buf.readUtf(MAX_NAME) : null;
        int rank = Math.max(1, buf.readVarInt());
        return new S2CRankChangePacket(newcomer, newcomerName, displacedName, rank);
    }

    // 由客户端入口登记，专用服务端上一直是 null
    @FunctionalInterface
    public interface Receiver {
        void accept(UUID newcomer, String newcomerName, @Nullable String displacedName, int rank);
    }

    @Nullable
    private static volatile Receiver receiver;

    public static void setReceiver(@Nullable Receiver value) {
        receiver = value;
    }

    public static void handle(S2CRankChangePacket packet) {
        Receiver target = receiver;
        if (target != null) {
            target.accept(packet.newcomer, packet.newcomerName, packet.displacedName, packet.rank);
        }
    }

    @Override
    public CustomPacketPayload.Type<S2CRankChangePacket> type() {
        return TYPE;
    }
}
