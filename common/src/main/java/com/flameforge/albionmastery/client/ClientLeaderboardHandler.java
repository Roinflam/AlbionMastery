package com.flameforge.albionmastery.client;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.client.screen.LeaderboardScreen;
import com.flameforge.albionmastery.client.screen.MasteryScreen;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.leaderboard.LeaderboardPeriod;
import com.flameforge.albionmastery.leaderboard.LeaderboardRow;
import com.flameforge.albionmastery.leaderboard.LeaderboardSort;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.network.S2CLeaderboardPacket;
import com.flameforge.albionmastery.network.S2CPlayerMasteryPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import javax.annotation.Nullable;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

// 两种包都只在排行榜界面还开着时处理：点完刷新又关了界面，回包晚到不该突然弹出来。
// 某人的整份数据是分片来的，这里攒齐了再解压、解析、开界面。
public final class ClientLeaderboardHandler {

    // 同一时间只会等一个人的数据，-1 表示没有
    private static int transferId = -1;

    private static int received;

    private static ByteArrayOutputStream pending;

    private ClientLeaderboardHandler() {
    }

    public static void acceptRows(S2CLeaderboardPacket.Status status, boolean periodsEnabled,
                                  LeaderboardPeriod period, LeaderboardSort sort,
                                  List<LeaderboardRow> rows, @Nullable int[] ranks, int selfRank,
                                  @Nullable LeaderboardRow selfRow, int total, String query, int matched) {
        if (Minecraft.getInstance().screen instanceof LeaderboardScreen screen) {
            screen.onRowsReceived(status, periodsEnabled, period, sort, rows, ranks, selfRank, selfRow, total,
                    query, matched);
        }
    }

    public static void acceptPlayerChunk(UUID uuid, String name, boolean found, int transfer,
                                         int chunkIndex, int chunkCount, byte[] chunk) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.screen instanceof LeaderboardScreen screen)) {
            reset();
            return;
        }
        if (!found) {
            reset();
            if (transfer == S2CPlayerMasteryPacket.TRANSFER_TOO_FAST) {
                screen.onPlayerTooFast(uuid);
            } else {
                screen.onPlayerMissing(uuid);
            }
            return;
        }
        if (transfer != transferId || pending == null) {
            transferId = transfer;
            received = 0;
            pending = new ByteArrayOutputStream(chunk.length * chunkCount);
        }
        // 片错序或者重复只可能是包被动过手脚，整次作废
        if (chunkIndex != received) {
            AmMod.LOGGER.warn("专精数据分片错序：期望 {} 收到 {}，丢弃本次传输", received, chunkIndex);
            reset();
            screen.onPlayerMissing(uuid);
            return;
        }
        pending.write(chunk, 0, chunk.length);
        received++;
        if (received < chunkCount) {
            return;
        }
        byte[] bytes = pending.toByteArray();
        reset();

        CompoundTag data;
        try {
            data = NbtIo.readCompressed(new ByteArrayInputStream(bytes), NbtAccounter.unlimitedHeap());
        } catch (IOException exception) {
            AmMod.LOGGER.error("解压玩家专精数据失败: {}", name, exception);
            screen.onPlayerMissing(uuid);
            return;
        }
        openPlayer(minecraft, screen, uuid, name, data);
    }

    private static void openPlayer(Minecraft minecraft, LeaderboardScreen screen, UUID uuid,
                                   String name, CompoundTag data) {
        // 走和读档同一条路：键校验、特化校验都在 deserializeNBT 里，
        // 再按服务端下发的曲线把等级算出来，界面上的数字就和他本人看到的一样
        MasteryData parsed = new MasteryData();
        parsed.deserializeNBT(data);
        MasteryConfig.Snapshot snapshot = ClientMasteryCache.snapshot();
        parsed.recomputeLevels(snapshot.weaponCurve(), snapshot.typeCurve(), snapshot.overallCurve());
        parsed.clearDirty();
        screen.onPlayerLoaded(uuid);
        MutableComponent owner = Component.literal(name);
        Component badge = screen.badgeOf(uuid);
        if (badge != null) {
            owner = owner.append(Component.literal(" \u00B7 ")).append(badge);
        }
        minecraft.setScreen(new MasteryScreen(parsed, owner, screen));
    }

    public static void acceptRankChange(UUID newcomer, String newcomerName, @Nullable String displacedName, int rank) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean self = minecraft.player != null && minecraft.player.getUUID().equals(newcomer);
        Component rankWord = Component.translatable("msg.albionmastery.leaderboard.rank_word_" + rank);
        Component detail;
        if (self) {
            detail = Component.translatable("msg.albionmastery.leaderboard.you_reached", rankWord);
        } else if (displacedName == null) {
            detail = Component.translatable("msg.albionmastery.leaderboard.reached", newcomerName, rankWord);
        } else {
            detail = Component.translatable("msg.albionmastery.leaderboard.replaced", newcomerName,
                    displacedName, rankWord);
        }
        Component title = Component.translatable("gui.albionmastery.leaderboard.badge_" + rank,
                Component.translatable(LeaderboardPeriod.ALL.labelKey()));
        MasteryToastManager.pushRank(title, detail, newcomer, newcomerName, self);
    }

    private static void reset() {
        transferId = -1;
        received = 0;
        pending = null;
    }
}
