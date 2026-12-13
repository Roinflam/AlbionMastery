package com.flameforge.albionmastery.platform;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

import javax.annotation.Nullable;
import java.nio.file.Path;
import java.util.Optional;

public interface Platform {

    static Platform get() {
        return Holder.INSTANCE;
    }

    String name();

    // 模组构造之前列表还没建好，按加载前的清单答
    boolean isModLoaded(String modId);

    Optional<String> modVersion(String modId);

    Optional<String> modDisplayName(String modId);

    // 单人游戏的内置服务端也算
    boolean isClient();

    boolean isDedicatedServer();

    boolean isDevelopment();

    Path gameDir();

    Path configDir();

    // 客户端上没进世界、专用服还没起好时为 null
    @Nullable
    MinecraftServer currentServer();

    boolean isFakePlayer(Player player);

    Entity partParent(Entity entity);

    // 武器目录和专精罗盘按这个顺序排，要和各平台原先的遍历顺序一致：
    // Forge 是注册表登记的先后，和原版注册表的编号顺序不一样
    Iterable<Item> items();

    final class Holder {
        static final Platform INSTANCE = Services.load(Platform.class);

        private Holder() {
        }
    }
}
