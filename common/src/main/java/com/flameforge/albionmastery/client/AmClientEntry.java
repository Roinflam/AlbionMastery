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

/**
 * 客户端的事件入口，和 {@code AmEntry} 一样只收原版参数。{@link #init()} 在模组构造阶段由平台入口调一次，
 * 把两端共用代码要回调到客户端的地方（S2C 包的处理、特化取本地数据）登记上。
 */
public final class AmClientEntry {

    // 平台侧只在客户端存在的每 tick 补挂和断线清理（Forge 上是铁魔法施法动作的倍速）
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

    /** 标签重载了（进存档、数据包重载）：武器清单里的判定读标签，标记重建。 */
    public static void onTagsReloaded() {
        ClientWeaponRegistry.invalidate();
    }

    public static void onClientTickEnd() {
        // 施法倍速的补挂要每 tick 走，开着界面时别人也在施法，不能跟着下面的提前返回一起跳过
        for (Runnable hook : TICK_HOOKS) {
            hook.run();
        }
        // 各来源自己的每 tick 补挂（TACZ 换弹动作的实测倍速）同理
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

    /** 断开连接时清空本地缓存，防止下次进服看到上一局的数据。 */
    public static void onDisconnect() {
        for (Runnable hook : CLEAR_HOOKS) {
            hook.run();
        }
        ClientSources.clearAll();
        ClientMasteryCache.reset();
        RankCeremony.clear();
    }

    /** HUD 上的升级提示，每帧画一次。 */
    public static void onRenderHud(GuiGraphics guiGraphics) {
        // 开着界面时改在界面之上画（见下面）：HUD 在界面底下，罗盘的背景几乎不透明，
        // 在罗盘里点「满级」弹出来的横幅以前只能听见声音看不见
        if (Minecraft.getInstance().screen != null) {
            return;
        }
        MasteryToastManager.render(guiGraphics);
    }

    /** 段位晋升动画，画在 HUD 最上层。 */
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

    /** 开着界面时画在界面之上。 */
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

    /** 资源包重载：段位徽章贴图和界面背景图重新读。 */
    public static void onResourcesReloaded() {
        RankEmblem.invalidateTextures();
        MasteryPalette.invalidateBackground();
    }

    /** 客户端配置加载或改动后。 */
    public static void onClientConfigChanged() {
        MasteryPalette.reload();
    }
}
