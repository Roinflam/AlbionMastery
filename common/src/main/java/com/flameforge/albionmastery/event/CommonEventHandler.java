package com.flameforge.albionmastery.event;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.command.MasteryCommand;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.leaderboard.MasteryLeaderboard;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryExperienceHook;
import com.flameforge.albionmastery.mastery.rank.MasteryRankTracker;
import com.flameforge.albionmastery.mastery.spec.SpecMoveSpeed;
import com.flameforge.albionmastery.mastery.spec.SpecMigration;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.platform.AmNet;
import com.flameforge.albionmastery.network.S2CSyncMasteryPacket;
import com.flameforge.albionmastery.network.S2CUpdateMasteryPacket;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import com.flameforge.albionmastery.weapon.compat.BowSupport;
import com.flameforge.albionmastery.mastery.spec.MeleeSwingTracker;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import javax.annotation.Nullable;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;

public final class CommonEventHandler {

    private static int tickCounter = 0;

    private static int leaderboardTickCounter = 0;

    private static final List<Runnable> TICK_END_TASKS = new ArrayList<>();
    private static final List<Consumer<ServerPlayer>> LOGIN_TASKS = new ArrayList<>();

    private CommonEventHandler() {
    }

    // 上面那条按主手算，副手也能拉弓，所以开始使用的那一刻再按这把弓重挂一次
    public static void onUseItemStart(LivingEntity entity, ItemStack item) {
        if (entity instanceof ServerPlayer player) {
            SpecMoveSpeed.refreshDrawSpeed(player, item);
        }
    }

    public static void onUseItemStop(LivingEntity entity, ItemStack item) {
        if (entity instanceof ServerPlayer player
                && BowSupport.isBowOrCrossbow(item)) {
            SpecMoveSpeed.refresh(player);
        }
    }

    // 排在本类的同步之后、特化之前。甜蜜魔法的施法窗口本该在施法方法返回时关掉，施法链路里有谁抛了异常就被跳过，窗口会一直开着，之后所有人的法力消耗、冷却都按这个人的特化算；
    // 窗口本来就不跨 tick，每 tick 末清一次是安全的兜底
    public static void onServerTickEndSources() {
        for (Runnable task : TICK_END_TASKS) {
            task.run();
        }
    }

    // 只在模组构造阶段、来源判定启用之后调
    public static void addTickEndTask(Runnable task) {
        TICK_END_TASKS.add(task);
    }

    // 在特化迁移和退点之前跑；只在模组构造阶段、来源判定启用之后登记。
    // 任务要能重复跑：Fabric 上加入当刻跑一次，频道登记完的登录处理里还会再跑一次
    public static void addLoginTask(Consumer<ServerPlayer> task) {
        LOGIN_TASKS.add(task);
    }

    // Fabric 加入当刻先调一次，免得推迟登录处理那几秒里先按旧数据同步出去
    public static void runLoginTasks(ServerPlayer player) {
        for (Consumer<ServerPlayer> task : LOGIN_TASKS) {
            try {
                task.accept(player);
            } catch (RuntimeException | LinkageError exception) {
                // 一条整理失败不能挡住后面的特化迁移和同步。抛在读回之前等于没动；读回之后才抛的，
                // 花超的部分由随后的特化迁移照常退。第三方模组换了版本时这里多半是 NoClassDefFoundError 一类
                AmMod.LOGGER.error("玩家 {} 登录时的存档整理失败，已跳过", player.getGameProfile().getName(), exception);
            }
        }
    }

    public static void onRegisterCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        MasteryCommand.register(dispatcher);
    }

    // 拔刀剑的定义在数据包里，所以 /reload 后要丢掉服务端武器清单的缓存
    public static void onDatapackSync(@Nullable ServerPlayer target) {
        if (target == null) {
            WeaponCatalog.invalidate();
        }
    }

    // 别让单人世界退出后还攥着上一个服务端
    public static void onServerStopped() {
        WeaponCatalog.invalidate();
        MasteryRankTracker.clear();
    }

    public static void onPlayerClone(Player original, Player fresh) {
        MasteryData oldData = MasteryHelper.get(original);
        MasteryData newData = MasteryHelper.get(fresh);
        if (oldData != null && newData != null) {
            newData.copyFrom(oldData);
        }
    }

    public static void onPlayerLoggedIn(Player entity) {
        if (entity instanceof ServerPlayer player) {
            // 改版前的特化存档迁移到分级特化、花超的点数退掉，都要赶在第一次全量同步之前
            runLoginTasks(player);
            SpecMigration.onLogin(player);
            syncFull(player);
            // 移速修饰符不存盘，登录后按当前主手重挂一次
            SpecMoveSpeed.refresh(player);
            // 登录就记一笔：名字可能改过，而且没上榜的老玩家第一次装上本版本也得进榜
            recordLeaderboard(player);
        }
    }

    // 实体马上就没了，现在不记就得等他下次上线
    public static void onPlayerLoggedOut(Player entity) {
        if (entity instanceof ServerPlayer player) {
            recordLeaderboard(player);
            MeleeSwingTracker.forget(player);
            MasteryRankTracker.forget(player);
        }
    }

    // 这个事件只对玩家亲手点中的目标触发，横扫余伤和模组的溅射都不触发，
    // 正好用来把「一次挥砍」和「顺带扫到的」分开（见 MeleeSwingTracker）
    public static void onAttackEntity(Player entity, Entity target) {
        if (entity instanceof ServerPlayer player) {
            MeleeSwingTracker.mark(player, target);
        }
    }

    // 总开关关着就什么都不做，连存盘文件都不会创建
    private static void recordLeaderboard(ServerPlayer player) {
        if (!MasteryConfig.COMMON.leaderboardEnable.get()) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        try {
            MasteryLeaderboard board = MasteryLeaderboard.get(server);
            board.update(player);
            board.forgetSession(player.getUUID());
        } catch (Exception exception) {
            // 排行榜是附加功能，它出问题不能把登录 / 登出流程一起带崩
            AmMod.LOGGER.error("写入排行榜失败: {}", player.getGameProfile().getName(), exception);
        }
    }

    public static void onPlayerRespawn(Player entity) {
        if (entity instanceof ServerPlayer player) {
            syncFull(player);
            // 重生和换维度都会得到一个新的玩家实体，属性上的修饰符跟着没了，要重挂
            SpecMoveSpeed.refresh(player);
        }
    }

    public static void onPlayerChangedDimension(Player entity) {
        if (entity instanceof ServerPlayer player) {
            syncFull(player);
            SpecMoveSpeed.refresh(player);
        }
    }

    // 放在 END 阶段、按配置的间隔节流：霰弹枪 / 高射速武器同一 tick 内会有几十次经验变化，合并成一个包免得网络抖动
    public static void onServerTickEnd(@Nullable MinecraftServer server) {
        // 兜底发放没被 Mixin 接手的击杀奖励。放在节流之前每 tick 都跑，
        // 暂存表基本永远是空的，也就不会攥着过期的玩家引用
        MasteryExperienceHook.flushPending();

        int interval = MasteryConfig.COMMON.syncIntervalTicks.get();
        if (++tickCounter < interval) {
            return;
        }
        tickCounter = 0;

        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            flushDirty(player);
        }

        // 排行榜的定时刷新走另一个更慢的计数器：它要序列化整份数据，没必要跟同步包一个节奏
        if (MasteryConfig.COMMON.leaderboardEnable.get()) {
            int boardInterval = MasteryConfig.COMMON.leaderboardUpdateIntervalSeconds.get() * 20;
            leaderboardTickCounter += interval;
            if (leaderboardTickCounter >= boardInterval) {
                leaderboardTickCounter = 0;
                try {
                    MasteryLeaderboard.get(server).flushChanged(server);
                } catch (Exception exception) {
                    AmMod.LOGGER.error("排行榜定时刷新失败", exception);
                }
            }
        }
    }

    public static void syncFull(ServerPlayer player) {
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return;
        }
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        data.recomputeLevels(snapshot.weaponCurve(), snapshot.typeCurve(), snapshot.overallCurve());
        data.clearDirty();
        AmNet.get().sendTo(player, S2CSyncMasteryPacket.of(data, snapshot));
        MasteryRankTracker.evaluate(player, data);
        markLeaderboardChanged(player);
        // 等级、特化或配置变了，特化槽可能刚解锁 / 刚失效：挂在玩家属性上的移速、攻速、攻击距离跟着重算，
        // 不然要等换一次主手才生效
        SpecMoveSpeed.refresh(player);
    }

    private static void markLeaderboardChanged(ServerPlayer player) {
        if (!MasteryConfig.COMMON.leaderboardEnable.get()) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server != null) {
            MasteryLeaderboard.get(server).markChanged(player.getUUID());
        }
    }

    private static void flushDirty(ServerPlayer player) {
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return;
        }
        if (data.isNeedFullSync()) {
            syncFull(player);
            return;
        }
        if (!data.hasDirty()) {
            return;
        }

        Map<String, S2CSyncMasteryPacket.WeaponSync> weapons = new HashMap<>();
        for (String key : data.getDirtyWeapons()) {
            String typeKey = data.getWeaponTypeKey(key);
            weapons.put(key, new S2CSyncMasteryPacket.WeaponSync(
                    data.getWeaponXp(key), typeKey == null ? "" : typeKey));
        }
        Map<String, Long> types = new HashMap<>();
        for (String key : data.getDirtyTypes()) {
            types.put(key, data.getTypeXp(key));
        }
        Map<String, Long> overalls = new HashMap<>();
        for (String key : data.getDirtyOveralls()) {
            overalls.put(key, data.getOverallXp(key));
        }
        // 类型或来源的等级涨了，可能正好跨过特化槽的门槛；值没变时 refresh 什么都不做
        boolean slotsMayChange = !types.isEmpty() || !overalls.isEmpty();
        data.clearDirty();
        if (slotsMayChange) {
            SpecMoveSpeed.refresh(player);
        }

        if (!weapons.isEmpty() || !types.isEmpty() || !overalls.isEmpty()) {
            AmNet.get().sendTo(player, new S2CUpdateMasteryPacket(weapons, types, overalls));
            // 段位只看武器等级，只有武器经验变了才需要重算
            if (!weapons.isEmpty()) {
                MasteryRankTracker.evaluate(player, data);
            }
            markLeaderboardChanged(player);
        }
    }
}
