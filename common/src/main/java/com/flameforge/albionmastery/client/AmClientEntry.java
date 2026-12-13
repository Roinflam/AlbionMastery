package com.flameforge.albionmastery.client;

import com.flameforge.albionmastery.client.rank.RankCeremony;
import com.flameforge.albionmastery.client.rank.RankEmblem;
import com.flameforge.albionmastery.client.screen.MasteryPalette;
import com.flameforge.albionmastery.client.screen.MasteryScreen;
import com.flameforge.albionmastery.client.weapon.ClientSources;
import com.flameforge.albionmastery.client.weapon.ClientWeaponRegistry;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.network.S2CLeaderboardPacket;
import com.flameforge.albionmastery.network.S2CMasteryRankUpPacket;
import com.flameforge.albionmastery.network.S2CPlayerMasteryPacket;
import com.flameforge.albionmastery.network.S2CRankChangePacket;
import com.flameforge.albionmastery.network.S2CSyncMasteryPacket;
import com.flameforge.albionmastery.network.S2CUpdateMasteryPacket;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

// 和 AmEntry 一样只收原版参数；平台入口在模组构造阶段调一次 init()。
public final class AmClientEntry {

    // 平台侧才有的每 tick 补挂和断线清理，Forge 上是铁魔法施法动作的倍速
    private static final List<Runnable> TICK_HOOKS = new ArrayList<>();
    private static final List<Runnable> CLEAR_HOOKS = new ArrayList<>();

    private AmClientEntry() {
    }

    public static void addTickHook(Runnable hook) {
        TICK_HOOKS.add(hook);
    }

    public static void addClearHook(Runnable hook) {
        CLEAR_HOOKS.add(hook);
    }

    public static void init() {
        S2CSyncMasteryPacket.setReceiver(ClientMasteryCache::acceptFullSync);
        com.flameforge.albionmastery.item.AmItems.setTomeXpView(tier -> ClientMasteryCache.snapshot().tomeXp(tier));
        S2CUpdateMasteryPacket.setReceiver(ClientMasteryCache::acceptDelta);
        S2CLeaderboardPacket.setReceiver(ClientLeaderboardHandler::acceptRows);
        S2CPlayerMasteryPacket.setReceiver(ClientLeaderboardHandler::acceptPlayerChunk);
        S2CRankChangePacket.setReceiver(ClientLeaderboardHandler::acceptRankChange);
        S2CMasteryRankUpPacket.setReceiver(RankCeremony::enqueue);
        SpecializationEffects.setClientView(new SpecializationEffects.ClientView() {
            @Override
            public boolean isLocalPlayer(Player player) {
                return ClientMasteryCache.isLocalPlayer(player);
            }

            @Override
            public MasteryData data() {
                return ClientMasteryCache.data();
            }

            @Override
            public MasteryConfig.Snapshot snapshot() {
                return ClientMasteryCache.snapshot();
            }
        });
    }

    public static void onTagsReloaded() {
        ClientWeaponRegistry.invalidate();
    }

    public static void onClientTickEnd() {
        // 施法倍速的补挂要每 tick 走，开着界面时别人也在施法，不能跟着下面的提前返回一起跳过
        for (Runnable hook : TICK_HOOKS) {
            hook.run();
        }
        ClientSources.tickAll();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null) {
            return;
        }
        // 用 while 消费掉这一帧内堆积的所有点击，避免松手后又弹一次界面
        boolean open = false;
        while (KeyBindings.OPEN_MASTERY.consumeClick()) {
            open = true;
        }
        if (open) {
            minecraft.setScreen(new MasteryScreen());
        }
    }

    public static void onDisconnect() {
        for (Runnable hook : CLEAR_HOOKS) {
            hook.run();
        }
        ClientSources.clearAll();
        ClientMasteryCache.reset();
        RankCeremony.clear();
    }

    public static void onRenderHud(GuiGraphics guiGraphics) {
        // 开着界面时 HUD 在界面底下，罗盘背景几乎不透明，横幅得在 onScreenRenderPost 里画才看得见
        if (Minecraft.getInstance().screen != null) {
            return;
        }
        MasteryToastManager.render(guiGraphics);
    }

    public static void onRenderHudTop(GuiGraphics guiGraphics) {
        if (Minecraft.getInstance().screen != null) {
            return;
        }
        guiGraphics.pose().pushPose();
        // 压在升级横幅（200）和物品栏图标之上
        guiGraphics.pose().translate(0.0F, 0.0F, 300.0F);
        RankCeremony.render(guiGraphics);
        guiGraphics.pose().popPose();
    }

    public static void onScreenRenderPost(GuiGraphics guiGraphics) {
        guiGraphics.pose().pushPose();
        // 比罗盘的顶栏（600）和物品提示都高
        guiGraphics.pose().translate(0.0F, 0.0F, 800.0F);
        MasteryToastManager.render(guiGraphics);
        guiGraphics.pose().popPose();

        // 段位晋升动画后画，按先后压在横幅上面。横幅先走也能当帧让位：
        // 排着队、这一帧就要开播的一场，RankCeremony.isActive 已经算作在播
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 850.0F);
        RankCeremony.render(guiGraphics);
        guiGraphics.pose().popPose();
    }

    public static List<KeyMapping> keyMappings() {
        return List.of(KeyBindings.OPEN_MASTERY);
    }

    public static void onResourcesReloaded() {
        RankEmblem.invalidateTextures();
        MasteryPalette.invalidateBackground();
    }

    public static void onClientConfigChanged() {
        MasteryPalette.reload();
    }
}
