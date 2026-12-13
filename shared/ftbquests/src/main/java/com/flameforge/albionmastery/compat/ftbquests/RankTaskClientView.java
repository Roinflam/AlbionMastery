package com.flameforge.albionmastery.compat.ftbquests;

import dev.ftb.mods.ftblibrary.icon.Icon;

// 由客户端经 MasteryRankTask.setClientView 登记；任务类两端都会加载，不能直接引用客户端类
public interface RankTaskClientView {

    Icon emblem(int rank);

    int selfRank();

    long selfRankXp();

    int xpPerLevel();

    boolean canEdit();

    void openMasteryScreen();
}
