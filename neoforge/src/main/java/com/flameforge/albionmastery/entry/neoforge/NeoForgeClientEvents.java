package com.flameforge.albionmastery.entry.neoforge;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.client.AmClientEntry;
import com.flameforge.albionmastery.client.CastSpeedSync;
import com.flameforge.albionmastery.config.MasteryConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

/**
 * NeoForge 总线上的客户端订阅，转调 {@link AmClientEntry}。
 */
@EventBusSubscriber(modid = AmMod.MOD_ID, value = Dist.CLIENT)
public final class NeoForgeClientEvents {

    private NeoForgeClientEvents() {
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
    public static void onClientTick(ClientTickEvent.Post event) {
        AmClientEntry.onClientTickEnd();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        AmClientEntry.onDisconnect();
    }

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        AmClientEntry.onScreenRenderPost(event.getGuiGraphics());
    }

    @EventBusSubscriber(modid = AmMod.MOD_ID, value = Dist.CLIENT)
    public static final class ModBus {

        private ModBus() {
        }

        @SubscribeEvent
        public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
            for (KeyMapping key : AmClientEntry.keyMappings()) {
                event.register(key);
            }
        }

        /** 放在所有 HUD 层最上面；自己注册的层不跟着 F1 隐藏，由入口那边判断。 */
        @SubscribeEvent
        public static void onRegisterLayers(RegisterGuiLayersEvent event) {
            event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(AmMod.MOD_ID, "overlay"),
                    (guiGraphics, deltaTracker) -> AmClientEntry.onRenderHud(guiGraphics));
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
