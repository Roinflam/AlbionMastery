package com.flameforge.albionmastery.compat.ftbquests;

import dev.ftb.mods.ftblibrary.icon.Icon;

/**
 * 段位任务在任务界面里要用到的客户端数据和动作，由客户端经 {@link MasteryRankTask#setClientView} 登记。
 * 任务类本身两端都会加载，不能直接引用客户端类。
 */
public interface RankTaskClientView {

    Icon emblem(int rank);

    int selfRank();

    long selfRankXp();

    int xpPerLevel();

    boolean canEdit();

    void openMasteryScreen();
}
