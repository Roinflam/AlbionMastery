package com.flameforge.albionmastery.leaderboard;

import net.minecraft.network.FriendlyByteBuf;

import java.util.UUID;

// 只放排名和概览要的几个数，不放整份专精数据：榜单一次发几十行，每行带几百件武器的话一个包就上 MB 了
public record LeaderboardRow(UUID uuid,
                             String name,
                             boolean online,
                             long updatedAt,
                             int maxed,
                             int levelSum,
                             long xpSum,
                             int unlocked,
                             int topLevel,
                             long topXp,
                             int specCount,
                             int typeMaxed,
                             int overallMaxed) {

    // 正版名字不超过 16，留余量给离线服的奇怪名字
    private static final int MAX_NAME = 48;

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(this.uuid);
        buf.writeUtf(this.name, MAX_NAME);
        buf.writeBoolean(this.online);
        buf.writeVarLong(this.updatedAt);
        buf.writeVarInt(this.maxed);
        buf.writeVarInt(this.levelSum);
        buf.writeVarLong(this.xpSum);
        buf.writeVarInt(this.unlocked);
        buf.writeVarInt(this.topLevel);
        buf.writeVarLong(this.topXp);
        buf.writeVarInt(this.specCount);
        buf.writeVarInt(this.typeMaxed);
        buf.writeVarInt(this.overallMaxed);
    }

    public static LeaderboardRow read(FriendlyByteBuf buf) {
        UUID uuid = buf.readUUID();
        String name = buf.readUtf(MAX_NAME);
        boolean online = buf.readBoolean();
        long updatedAt = Math.max(0L, buf.readVarLong());
        int maxed = Math.max(0, buf.readVarInt());
        int levelSum = Math.max(0, buf.readVarInt());
        long xpSum = Math.max(0L, buf.readVarLong());
        int unlocked = Math.max(0, buf.readVarInt());
        int topLevel = Math.max(0, buf.readVarInt());
        long topXp = Math.max(0L, buf.readVarLong());
        int specCount = Math.max(0, buf.readVarInt());
        int typeMaxed = Math.max(0, buf.readVarInt());
        int overallMaxed = Math.max(0, buf.readVarInt());
        return new LeaderboardRow(uuid, name, online, updatedAt, maxed, levelSum, xpSum, unlocked,
                topLevel, topXp, specCount, typeMaxed, overallMaxed);
    }

    // 服务端建榜时在线状态是临时查出来的，不存盘
    public LeaderboardRow withOnline(boolean isOnline) {
        if (isOnline == this.online) {
            return this;
        }
        return new LeaderboardRow(this.uuid, this.name, isOnline, this.updatedAt, this.maxed,
                this.levelSum, this.xpSum, this.unlocked, this.topLevel, this.topXp,
                this.specCount, this.typeMaxed, this.overallMaxed);
    }
}
