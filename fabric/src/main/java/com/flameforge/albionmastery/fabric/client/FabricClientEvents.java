package com.flameforge.albionmastery.fabric.client;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.client.AmClientEntry;
import com.flameforge.albionmastery.client.MasteryTooltipHandler;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

/** Fabric API 的客户端回调转调 {@link AmClientEntry}。 */
public final class FabricClientEvents {

    private static final ResourceLocation RELOAD_ID = new ResourceLocation(AmMod.MOD_ID, "client_resources");

    private FabricClientEvents() {
    }

    public static void register() {
        for (KeyMapping key : AmClientEntry.keyMappings()) {
            KeyBindingHelper.registerKeyBinding(key);
        }

        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> AmClientEntry.onClientTickEnd());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, minecraft) -> AmClientEntry.onDisconnect());
        // Forge 的 TagsUpdatedEvent 两端都发，客户端订阅也收得到单人服务端那次，这里同样不分
        CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> AmClientEntry.onTagsReloaded());

        // 回调打在 Gui.render 末尾，比所有 HUD 元素都晚，横幅和晋升动画按 Forge 上的先后接着画。
        // Forge 那两层不看 hideGui，这里也不看
        HudRenderCallback.EVENT.register((guiGraphics, partialTick) -> {
            AmClientEntry.onRenderHud(guiGraphics);
            AmClientEntry.onRenderHudTop(guiGraphics);
        });

        // Fabric 重新初始化界面前会清掉挂在它上面的回调，每次 init 挂一次不会叠
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) ->
                ScreenEvents.afterRender(screen).register((s, guiGraphics, mouseX, mouseY, partialTick) ->
                        AmClientEntry.onScreenRenderPost(guiGraphics)));

        ItemTooltipCallback.EVENT.register((stack, flag, lines) -> MasteryTooltipHandler.appendTooltip(stack, lines));

        // 属性栏改写不在这里：见 mixin.fabric.client.ItemStackAttributeDisplayMixin

        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                new SimpleSynchronousResourceReloadListener() {
                    @Override
                    public ResourceLocation getFabricId() {
                        return RELOAD_ID;
                    }

                    @Override
                    public void onResourceManagerReload(ResourceManager manager) {
                        AmClientEntry.onResourcesReloaded();
                    }
                });
    }
}
