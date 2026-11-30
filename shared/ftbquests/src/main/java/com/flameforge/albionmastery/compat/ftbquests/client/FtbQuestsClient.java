package com.flameforge.albionmastery.compat.ftbquests.client;

import com.flameforge.albionmastery.client.ClientMasteryCache;
import com.flameforge.albionmastery.client.rank.ClientRank;
import com.flameforge.albionmastery.client.screen.MasteryScreen;
import com.flameforge.albionmastery.compat.ftbquests.FtbQuestsCompat;
import com.flameforge.albionmastery.compat.ftbquests.MasteryRankTask;
import com.flameforge.albionmastery.compat.ftbquests.RankTaskClientView;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftbquests.client.ClientQuestFile;
import net.minecraft.client.Minecraft;

public final class FtbQuestsClient implements RankTaskClientView {

    private FtbQuestsClient() {
    }

    /**
     * 只在客户端调，FTB 任务没启用时什么都不做。会加载任务类，所以和登记任务类型一样放在模组构造之后。
     */
    public static void init() {
        if (FtbQuestsCompat.LOADED) {
            MasteryRankTask.setClientView(new FtbQuestsClient());
        }
    }

    @Override
    public Icon emblem(int rank) {
        return RankEmblemIcon.of(rank);
    }

    @Override
    public int selfRank() {
        return ClientRank.selfRank();
    }

    @Override
    public long selfRankXp() {
        return ClientRank.selfRankXp();
    }

    @Override
    public int xpPerLevel() {
        return ClientRank.xpPerLevel();
    }

    @Override
    public boolean canEdit() {
        return ClientQuestFile.canClientPlayerEdit();
    }

    @Override
    public void openMasteryScreen() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new MasteryScreen(ClientMasteryCache.data(), null, minecraft.screen));
    }
}
