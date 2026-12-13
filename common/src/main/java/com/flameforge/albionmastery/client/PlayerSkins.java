package com.flameforge.albionmastery.client;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.SkullBlockEntity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// 离线的人走原版玩家头颅用的 fetchGameProfile 异步补全皮肤，拉不到（离线服、名字不存在）就退回按 UUID 分的默认皮肤；
// 要访问网络，结果按 UUID 缓存，每人只拉一次。
public final class PlayerSkins {

    // 皮肤贴图本身由原版 SkinManager 缓存，这里只记地址
    private static final Map<UUID, ResourceLocation> CACHE = new HashMap<>();

    private static final Set<UUID> PENDING = new HashSet<>();

    private PlayerSkins() {
    }

    public static ResourceLocation skinOf(UUID uuid, String name) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientPacketListener connection = minecraft.getConnection();
        if (connection != null) {
            PlayerInfo info = connection.getPlayerInfo(uuid);
            if (info != null) {
                return info.getSkin().texture();
            }
        }
        ResourceLocation cached = CACHE.get(uuid);
        if (cached != null) {
            return cached;
        }
        if (!name.isEmpty() && PENDING.add(uuid)) {
            // 按名字补全 profile；查不到时退回只有 UUID 和名字的 profile，它没有材质，拿到的就是默认皮肤
            SkullBlockEntity.fetchGameProfile(name)
                    .thenCompose(found -> minecraft.getSkinManager().getOrLoad(found.orElse(new GameProfile(uuid, name))))
                    .handle((skin, error) -> {
                        // 完成时不一定在主线程，回主线程再动缓存，这两个集合不是线程安全的
                        minecraft.execute(() -> {
                            CACHE.put(uuid, error == null && skin != null
                                    ? skin.texture() : DefaultPlayerSkin.get(uuid).texture());
                            PENDING.remove(uuid);
                        });
                        return null;
                    });
        }
        return DefaultPlayerSkin.get(uuid).texture();
    }
}
