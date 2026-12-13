package com.flameforge.albionmastery.network;

import com.flameforge.albionmastery.AMIds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;

// 原版单包有 1 MB 死上限，不会自动拆，超了直接抛异常；所以先 gzip 压缩再切片，客户端收齐后拼回解压
// 同一通道的包按发送顺序到达，包里的序号只用来校验
public class S2CPlayerMasteryPacket implements CustomPacketPayload {

    private static final Logger LOGGER = LoggerFactory.getLogger("AlbionMastery");

    public static final CustomPacketPayload.Type<S2CPlayerMasteryPacket> TYPE =
            new CustomPacketPayload.Type<>(AMIds.of("player_mastery"));

    private static final int MAX_NAME = 48;

    // 留余量：1 MB 上限里还要装包头、UUID、名字和 Forge 的通道 ID
    private static final int CHUNK_SIZE = 900_000;

    private static final int MAX_CHUNK = CHUNK_SIZE + 1024;

    // 64 片 × 900 KB ≈ 55 MB 压缩后的数据，正常数据到不了
    private static final int MAX_CHUNKS = 64;

    private static int transferCounter = 0;

    // 正常传输号从 0 往上数，碰不上 -1
    public static final int TRANSFER_TOO_FAST = -1;

    private final UUID uuid;
    private final String name;
    private final boolean found;
    private final int transferId;
    private final int chunkIndex;
    private final int chunkCount;
    private final byte[] chunk;

    private S2CPlayerMasteryPacket(UUID uuid, String name, boolean found, int transferId,
                                   int chunkIndex, int chunkCount, byte[] chunk) {
        this.uuid = uuid;
        this.name = name;
        this.found = found;
        this.transferId = transferId;
        this.chunkIndex = chunkIndex;
        this.chunkCount = chunkCount;
        this.chunk = chunk;
    }

    // 压缩失败回一个「没找到」的包，免得客户端干等
    public static List<S2CPlayerMasteryPacket> of(UUID uuid, String name, CompoundTag data) {
        byte[] bytes;
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream(64 * 1024);
            NbtIo.writeCompressed(data, out);
            bytes = out.toByteArray();
        } catch (IOException exception) {
            LOGGER.error("压缩玩家专精数据失败: {}", name, exception);
            return List.of(notFound(uuid));
        }
        int count = Math.max(1, (bytes.length + CHUNK_SIZE - 1) / CHUNK_SIZE);
        if (count > MAX_CHUNKS) {
            // 压缩后还有几十 MB 只可能是数据坏了，不发，免得把客户端撑爆
            LOGGER.error("玩家 {} 的专精数据压缩后仍有 {} 字节，超出上限，不发送", name, bytes.length);
            return List.of(notFound(uuid));
        }
        int transferId = transferCounter++;
        List<S2CPlayerMasteryPacket> packets = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int from = i * CHUNK_SIZE;
            int to = Math.min(bytes.length, from + CHUNK_SIZE);
            packets.add(new S2CPlayerMasteryPacket(uuid, name, true, transferId, i, count,
                    Arrays.copyOfRange(bytes, from, to)));
        }
        return packets;
    }

    public static S2CPlayerMasteryPacket tooFast(UUID uuid) {
        return new S2CPlayerMasteryPacket(uuid, "", false, TRANSFER_TOO_FAST, 0, 1, new byte[0]);
    }

    public static S2CPlayerMasteryPacket notFound(UUID uuid) {
        return new S2CPlayerMasteryPacket(uuid, "", false, 0, 0, 1, new byte[0]);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(this.uuid);
        buf.writeUtf(this.name, MAX_NAME);
        buf.writeBoolean(this.found);
        buf.writeVarInt(this.transferId);
        buf.writeVarInt(this.chunkIndex);
        buf.writeVarInt(this.chunkCount);
        buf.writeByteArray(this.chunk);
    }

    public static S2CPlayerMasteryPacket decode(FriendlyByteBuf buf) {
        UUID uuid = buf.readUUID();
        String name = buf.readUtf(MAX_NAME);
        boolean found = buf.readBoolean();
        int transferId = buf.readVarInt();
        int chunkIndex = buf.readVarInt();
        int chunkCount = buf.readVarInt();
        if (chunkCount < 1 || chunkCount > MAX_CHUNKS || chunkIndex < 0 || chunkIndex >= chunkCount) {
            throw new IllegalArgumentException("AlbionMastery: 专精数据分片序号非法 "
                    + chunkIndex + "/" + chunkCount);
        }
        byte[] chunk = buf.readByteArray(MAX_CHUNK);
        return new S2CPlayerMasteryPacket(uuid, name, found, transferId, chunkIndex, chunkCount, chunk);
    }

    // 由客户端入口登记，专用服务端上一直是 null
    @FunctionalInterface
    public interface Receiver {
        void accept(UUID uuid, String name, boolean found, int transfer, int chunkIndex, int chunkCount,
                    byte[] chunk);
    }

    @Nullable
    private static volatile Receiver receiver;

    public static void setReceiver(@Nullable Receiver value) {
        receiver = value;
    }

    public static void handle(S2CPlayerMasteryPacket packet) {
        Receiver target = receiver;
        if (target != null) {
            target.accept(packet.uuid, packet.name, packet.found, packet.transferId, packet.chunkIndex, packet.chunkCount, packet.chunk);
        }
    }

    @Override
    public CustomPacketPayload.Type<S2CPlayerMasteryPacket> type() {
        return TYPE;
    }
}
