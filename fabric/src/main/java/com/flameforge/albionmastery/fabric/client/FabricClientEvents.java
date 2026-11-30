package com.flameforge.albionmastery.fabric.client;

import com.flameforge.albionmastery.client.AmClientEntry;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;

/** Fabric API 的客户端回调转调 {@link AmClientEntry}。 */
public final class FabricClientEvents {

    private FabricClientEvents() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> AmClientEntry.onClientTickEnd());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, minecraft) -> AmClientEntry.onDisconnect());
        // Forge 的 TagsUpdatedEvent 两端都发，客户端订阅也收得到单人服务端那次，这里同样不分
        CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> AmClientEntry.onTagsReloaded());

        // TODO 按键（KeyBindingHelper 登记 AmClientEntry.keyMappings()）
        // TODO HUD：HudRenderCallback 里先 onRenderHud 再 onRenderHudTop（晋升动画画在最上层）
        // TODO 开着界面时的上层绘制：ScreenEvents.AFTER_INIT 里给每个界面挂 afterRender → onScreenRenderPost
        // TODO 提示框插行：ItemTooltipCallback
        // TODO 提示框属性行改写：ModifyItemAttributeModifiersCallback，先判 ClientPlatform.isClientLogicThread()
        // TODO 资源重载：ResourceManagerHelper 登记客户端资源的重载监听 → onResourcesReloaded
    }
}
