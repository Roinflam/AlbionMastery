package com.flameforge.albionmastery.entry.forge;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.client.AmClientEntry;
import com.flameforge.albionmastery.client.CastSpeedSync;
import com.flameforge.albionmastery.config.MasteryConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;

/**
 * Forge 总线上的客户端订阅，转调 {@link AmClientEntry}。
 */
@Mod.EventBusSubscriber(modid = AmMod.MOD_ID, value = Dist.CLIENT)
public final class ForgeClientEvents {

    private ForgeClientEvents() {
    }

    /** 模组构造阶段由入口在客户端调一次。 */
    public static void init() {
        // 施法倍速的补挂原先排在各来源 tick 之前，挂成第一个钩子保持先后
        AmClientEntry.addTickHook(CastSpeedSync::tick);
        AmClientEntry.addClearHook(CastSpeedSync::clear);
        AmClientEntry.init();
    }

    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        AmClientEntry.onTagsReloaded();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            AmClientEntry.onClientTickEnd();
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        AmClientEntry.onDisconnect();
    }

    /** RenderGuiOverlayEvent 每个 HUD 元素各触发一次，只挂物品栏那一层，一帧画一次。 */
    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() == VanillaGuiOverlay.HOTBAR.type()) {
            AmClientEntry.onRenderHud(event.getGuiGraphics());
        }
    }

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        AmClientEntry.onScreenRenderPost(event.getGuiGraphics());
    }

    @Mod.EventBusSubscriber(modid = AmMod.MOD_ID, value = Dist.CLIENT,
            bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {

        private ModBus() {
        }

        @SubscribeEvent
        public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
            for (KeyMapping key : AmClientEntry.keyMappings()) {
                event.register(key);
            }
        }

        /**
         * 晋升动画放在所有 HUD 元素最上面，不挂物品栏那一层的 Post：换了自定义物品栏的 HUD 模组会取消原版物品栏，
         * 那一层的 Post 就不触发了。开着界面时改由界面绘制那边画，两处互斥。
         */
        @SubscribeEvent
        public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
            event.registerAboveAll("rank_ceremony",
                    (gui, guiGraphics, partialTick, width, height) -> AmClientEntry.onRenderHudTop(guiGraphics));
        }

        @SubscribeEvent
        public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) manager -> AmClientEntry.onResourcesReloaded());
        }

        @SubscribeEvent
        public static void onConfigLoading(ModConfigEvent.Loading event) {
            if (event.getConfig().getSpec() == MasteryConfig.CLIENT_SPEC) {
                AmClientEntry.onClientConfigChanged();
            }
        }

        @SubscribeEvent
        public static void onConfigReloading(ModConfigEvent.Reloading event) {
            if (event.getConfig().getSpec() == MasteryConfig.CLIENT_SPEC) {
                AmClientEntry.onClientConfigChanged();
            }
        }
    }
}
