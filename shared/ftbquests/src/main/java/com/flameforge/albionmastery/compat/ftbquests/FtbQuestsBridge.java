package com.flameforge.albionmastery.compat.ftbquests;

import dev.architectury.hooks.level.entity.PlayerHooks;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

// 只能经 FtbQuestsCompat 在确认装了 FTB 任务之后调用：签名和方法体里全是 FTB 的类，没装时一加载就会找不到类
final class FtbQuestsBridge {

    private FtbQuestsBridge() {
    }

    static void register() {
        MasteryRankTask.type = TaskTypes.register(MasteryRankTask.TYPE_ID, MasteryRankTask::new,
                MasteryRankTask::typeIcon);
    }

    static void recheck(ServerPlayer player) {
        ServerQuestFile file = ServerQuestFile.INSTANCE;
        if (file == null || PlayerHooks.isFake(player)) {
            return;
        }
        // 正处在 FTB 的玩家上下文里，多半是任务奖励里的命令改了专精等级、同步后一路调到这里。
        // withPlayerContext 退出时把当前玩家清成 null 而不是恢复原值，嵌套进去会让外层接着自动领取的
        // 队伍奖励落到别的队员手里；外层也可能是另一名玩家，不能借他的上下文提交这个队伍的任务。
        if (file.getCurrentPlayer() != null) {
            deferRecheck(player);
            return;
        }
        // 刚登录、FTB 队伍还没建好时拿不到队伍数据，交给 FTB 自己的登录检查
        TeamData data = file.getOrCreateTeamData(player);
        if (data == null || data.isLocked()) {
            return;
        }
        List<MasteryRankTask> tasks = file.collect(MasteryRankTask.class);
        if (tasks.isEmpty()) {
            return;
        }
        file.withPlayerContext(player, () -> {
            for (MasteryRankTask task : tasks) {
                if (!data.isCompleted(task) && data.canStartTasks(task.getQuest())) {
                    task.submitTask(data, player);
                }
            }
        });
    }

    // 到时按 UUID 重新取玩家：已经下线就不查，死亡重生过就换成新的玩家对象
    // 到时仍在别人的上下文里（照理不会）也不再往后推，留给 5 秒一次的兜底，免得在任务队列里反复续命
    private static void deferRecheck(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        UUID uuid = player.getUUID();
        server.tell(new TickTask(server.getTickCount(), () -> {
            ServerPlayer current = server.getPlayerList().getPlayer(uuid);
            ServerQuestFile file = ServerQuestFile.INSTANCE;
            if (current != null && file != null && file.getCurrentPlayer() == null) {
                FtbQuestsCompat.recheck(current);
            }
        }));
    }
}
