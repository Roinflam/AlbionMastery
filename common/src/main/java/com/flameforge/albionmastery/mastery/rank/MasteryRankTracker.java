package com.flameforge.albionmastery.mastery.rank;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.network.S2CMasteryRankUpPacket;
import com.flameforge.albionmastery.platform.AmNet;
import com.flameforge.albionmastery.platform.PlatformEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

// 挂在同步之后而不是加经验的地方：经验入口有击杀、命中、指令、管理界面、配置重载好几条，最后都要走增量或全量同步，这里一处就能接住。
// 晋升包紧跟在同步包后面发，客户端播动画时缓存里已经是新的段位经验；只在服务端主线程调用。
public final class MasteryRankTracker {

    // 不存盘：登录那一次只建基线，不算变化
    private static final Map<UUID, Long> LAST_RANK_XP = new HashMap<>();

    private MasteryRankTracker() {
    }

    // 数据里的等级缓存必须已是新的（增量路径由加经验时维护，全量路径刚重算过）。
    // 上次判定以来有武器靠打怪升了级，这次的晋升算打怪练出来的，通告全服；管理指令、管理界面、配置重载引起的只告诉本人
    public static void evaluate(ServerPlayer player, MasteryData data) {
        boolean fromGameplay = data.consumeGameplayWeaponLevelUp();
        long rankXp = MasteryRank.rankXpOf(data, MasteryConfig.serverSnapshot().rankXpPerWeaponLevel);
        int rank = MasteryRank.rankFor(rankXp);

        Long last = LAST_RANK_XP.put(player.getUUID(), rankXp);
        if (last == null || last != rankXp) {
            if (last != null) {
                postChanged(player, last, rankXp, fromGameplay);
            }
            // 登录那次也查一遍：FTB 自己的登录检查不一定排在本模组之后
            recheckQuests(player);
        }

        int seen = data.getRankSeen();
        if (seen < 0) {
            // 老存档第一次遇到段位功能：评定一次，有段位就播「段位评定」，不通告
            data.setRankSeen(rank);
            if (rank > 0) {
                AmNet.get().sendTo(player, new S2CMasteryRankUpPacket(0, rank, true));
                player.sendSystemMessage(Component.translatable("msg.albionmastery.rank.initial",
                        rankName(rank), rank, String.format(Locale.ROOT, "%,d", rankXp)));
            }
        } else if (rank > seen) {
            data.setRankSeen(rank);
            AmNet.get().sendTo(player, new S2CMasteryRankUpPacket(seen, rank, false));
            announce(player, rank, fromGameplay);
        } else if (rank < seen) {
            // 掉段（服主调低了等级上限、管理员清了数据）不提示，只把记录压下来，重新练上去时照样播
            data.setRankSeen(rank);
        }
    }

    private static void announce(ServerPlayer player, int rank, boolean fromGameplay) {
        MinecraftServer server = player.getServer();
        if (fromGameplay && server != null && MasteryConfig.COMMON.rankUpBroadcast.get()) {
            server.getPlayerList().broadcastSystemMessage(Component.translatable(
                    "msg.albionmastery.rank.broadcast", player.getDisplayName(), rankName(rank), rank), false);
        } else {
            player.sendSystemMessage(Component.translatable("msg.albionmastery.rank.self", rankName(rank), rank));
        }
    }

    private static MutableComponent rankName(int rank) {
        return MasteryRank.name(rank).copy()
                .withStyle(style -> style.withColor(TextColor.fromRgb(MasteryRank.chatColor(rank))).withBold(true));
    }

    // 监听方出错只记日志：段位是附加功能，不能把同步流程一起带崩
    private static void postChanged(ServerPlayer player, long oldRankXp, long newRankXp, boolean fromGameplay) {
        try {
            PlatformEvents.get().postRankChanged(player, oldRankXp, newRankXp, fromGameplay);
        } catch (Exception exception) {
            AmMod.LOGGER.error("段位变化事件的监听方出错: {}", player.getGameProfile().getName(), exception);
        }
    }

    // FTB 任务在 shared 里，由平台的登记处装上；没装时什么都不做
    private static Consumer<ServerPlayer> questRechecker = player -> {
    };

    public static void setQuestRechecker(Consumer<ServerPlayer> rechecker) {
        questRechecker = rechecker;
    }

    private static void recheckQuests(ServerPlayer player) {
        try {
            questRechecker.accept(player);
        } catch (Exception exception) {
            AmMod.LOGGER.error("FTB 任务重查段位失败: {}", player.getGameProfile().getName(), exception);
        }
    }

    // 最多落后一个同步间隔；变化后的那次同步会立刻通知任务重查，用的是新值
    @Nullable
    public static Long cachedRankXp(UUID uuid) {
        return LAST_RANK_XP.get(uuid);
    }

    public static void forget(ServerPlayer player) {
        LAST_RANK_XP.remove(player.getUUID());
    }

    // 单人存档退出再进是同一个进程，不清会带到下一个存档里
    public static void clear() {
        LAST_RANK_XP.clear();
    }
}
