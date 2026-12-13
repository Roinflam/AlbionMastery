package com.flameforge.albionmastery.compat.ftbquests;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.minecraft.server.level.ServerPlayer;

// FTB 任务是可选依赖：这个类不引用任何 FTB 的类，对外的方法先判 LOADED 再转给 FtbQuestsBridge，
// 没装时那边的类一个都不会被加载，其它地方随便调这里都安全
public final class FtbQuestsCompat {

    public static final String MOD_ID = "ftbquests";

    public static final boolean LOADED = SourceGate.isEnabled(SourceGateRules.FTBQUESTS);

    private FtbQuestsCompat() {
    }

    // 由平台入口调一次，必须在主线程上、所有模组构造完之后：
    // FTB 任务自己也往同一张不加锁的类型表里登记，并行构造期间同时写有概率把表写坏
    // 服务端要到服务器启动完才读任务文件，客户端进服才收到任务数据，这个时机足够早
    public static void registerTaskType() {
        if (LOADED) {
            FtbQuestsBridge.register();
        }
    }

    // 只能在服务端主线程调用；任务自己每 5 秒也会兜底查一次，这里只是让玩家升段后不用等
    // 段位经验在 FTB 处理任务的过程中变了（例如命令奖励加了经验）时，重查推迟到这个 tick 结束
    public static void recheck(ServerPlayer player) {
        if (!LOADED || player == null) {
            return;
        }
        try {
            FtbQuestsBridge.recheck(player);
        } catch (RuntimeException exception) {
            // 这一步挂在加经验的流程后面，别人模组里抛的异常不能把加经验本身打断
            AmMod.LOGGER.warn("重查 FTB 任务的专精段位失败：{}", player.getScoreboardName(), exception);
        }
    }
}
