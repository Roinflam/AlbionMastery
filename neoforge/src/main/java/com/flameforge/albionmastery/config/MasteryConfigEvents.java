package com.flameforge.albionmastery.config;

import com.flameforge.albionmastery.AlbionMastery;
import com.flameforge.albionmastery.event.CommonEventHandler;
import com.flameforge.albionmastery.leaderboard.MasteryLeaderboard;
import com.flameforge.albionmastery.mastery.DimensionXpBonus;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * COMMON 配置加载、重载之后要做的事。平台在自己的配置事件里判断是 COMMON 那份后转调。
 */
public final class MasteryConfigEvents {

    private MasteryConfigEvents() {
    }

    public static void onCommonLoaded() {
        // 先把旧版本的特化数值换成新默认值，再刷新快照
        MasteryConfig.migrateSpecBalance();
        MasteryConfig.refreshServerSnapshot();
        DimensionXpBonus.reload();
    }

    /**
     * 等级上限或曲线变了，排行榜上存的「满级数」这些概况就得按新曲线重算。
     * 重载事件可能来自文件监视线程，也可能是 save() 在当前线程同步发出的；SavedData 不能在别的线程上碰，
     * 一律用 server.execute 丢回主线程去做（在主线程上调用时直接执行）。
     */
    public static void onCommonReloaded() {
        MinecraftServer server = Platform.get().currentServer();
        if (server == null) {
            onCommonLoaded();
            return;
        }
        server.execute(() -> {
            // 换快照也放到主线程，和下面的全量同步紧挨着做：在监视线程上先换掉的话，
            // 中间插进来的一次增量冲刷会按新数值算出段位晋升，当成打怪练出来的
            onCommonLoaded();
            // 补录表、拆分口径都可能变了，服务端那份武器目录得跟着作废，
            // 不然管理指令还按旧口径写键（`/albionmastery config set` 那条路也会清）
            WeaponCatalog.invalidate();
            // 在线玩家按新曲线重算等级、拿到新的配置快照：伤害结算读的是缓存的等级，
            // 不重算的话改了等级上限或经验曲线要等重登才生效，客户端也一直拿着旧快照
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                CommonEventHandler.syncFull(player);
            }
            if (!MasteryConfig.COMMON.leaderboardEnable.get()) {
                return;
            }
            try {
                MasteryLeaderboard.get(server).recomputeAll();
            } catch (Exception exception) {
                AlbionMastery.LOGGER.error("配置重载后重算排行榜失败", exception);
            }
        });
    }
}
