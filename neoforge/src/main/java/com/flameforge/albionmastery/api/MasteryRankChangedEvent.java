package com.flameforge.albionmastery.api;

import com.flameforge.albionmastery.mastery.rank.MasteryRank;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * 只在服务端、NeoForge.EVENT_BUS 上发，不可取消。段位没变、只是经验变了也会发，只关心晋升的用 {@link #isRankUp()} 过滤。
 * 登录时只建立基线，离线期间的变化不补发。
 */
public class MasteryRankChangedEvent extends PlayerEvent {

    private final int oldRank;
    private final int newRank;
    private final long oldRankXp;
    private final long newRankXp;
    private final boolean fromGameplay;

    public MasteryRankChangedEvent(ServerPlayer player, long oldRankXp, long newRankXp, boolean fromGameplay) {
        super(player);
        this.oldRankXp = oldRankXp;
        this.newRankXp = newRankXp;
        this.oldRank = MasteryRank.rankFor(oldRankXp);
        this.newRank = MasteryRank.rankFor(newRankXp);
        this.fromGameplay = fromGameplay;
    }

    @Override
    public ServerPlayer getEntity() {
        return (ServerPlayer) super.getEntity();
    }

    public int getOldRank() {
        return this.oldRank;
    }

    public int getNewRank() {
        return this.newRank;
    }

    public long getOldRankXp() {
        return this.oldRankXp;
    }

    public long getNewRankXp() {
        return this.newRankXp;
    }

    public boolean isRankUp() {
        return this.newRank > this.oldRank;
    }

    /** 打怪练出来的为 true；管理指令、管理界面、服主改配置引起的变化为 false。 */
    public boolean isFromGameplay() {
        return this.fromGameplay;
    }
}
