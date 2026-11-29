package com.flameforge.albionmastery.compat.ftbquests;

import com.flameforge.albionmastery.AlbionMastery;
import com.flameforge.albionmastery.compat.ftbquests.forge.FtbQuestsForge;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.minecraft.server.level.ServerPlayer;

/**
 * FTB 任务联动的入口：多一种「专精段位」任务（{@code albionmastery:mastery_rank}）。
 *
 * <p>FTB 任务是可选依赖。这个类自己不引用任何 FTB 的类，对外的方法都先判 {@link #LOADED}
 * 再转给 {@link FtbQuestsBridge}；没装 FTB 任务时那边的类一个都不会被加载，其它地方随便调这里都安全。
 */
public final class FtbQuestsCompat {

    /** FTB 任务的模组 ID。 */
    public static final String MOD_ID = "ftbquests";

    /** FTB 任务装了、版本也在支持范围里。 */
    public static final boolean LOADED = SourceGate.isEnabled(SourceGateRules.FTBQUESTS);

    private FtbQuestsCompat() {
    }

    // 转给 Forge 侧；入口改调 FtbQuestsForge.init() 之后删掉
    public static void init() {
        FtbQuestsForge.init();
    }

    /**
     * 登记任务类型，没启用 FTB 任务时什么都不做。由平台入口调一次，必须在主线程上、所有模组构造完之后：
     * FTB 任务自己也往同一张不加锁的类型表里登记，并行构造期间同时写有概率把表写坏。
     * 服务端要到服务器启动完才读任务文件，客户端进服才收到任务数据，这个时机足够早。
     */
    public static void registerTaskType() {
        if (LOADED) {
            FtbQuestsBridge.register();
        }
    }

    /**
     * 玩家的段位经验变了，马上重查他所在队伍的「专精段位」任务。
     *
     * <p>只能在服务端主线程调用。没装 FTB 任务、任务文件还没载入时什么都不做。
     * 任务自己每 5 秒也会兜底查一次，这里只是让玩家升段后不用等。
     * 段位经验是在 FTB 自己处理任务的过程中变的（例如命令奖励加了经验），重查推迟到这个 tick 结束。
     *
     * @param player 段位经验变化的玩家
     */
    public static void recheck(ServerPlayer player) {
        if (!LOADED || player == null) {
            return;
        }
        try {
            FtbQuestsBridge.recheck(player);
        } catch (RuntimeException exception) {
            // 这一步挂在加经验的流程后面，别人模组里抛的异常不能把加经验本身打断
            AlbionMastery.LOGGER.warn("重查 FTB 任务的专精段位失败：{}", player.getScoreboardName(), exception);
        }
    }
}
