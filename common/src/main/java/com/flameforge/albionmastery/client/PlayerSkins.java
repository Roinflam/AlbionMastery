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

// 离线的人拼 GameProfile，走原版玩家头颅的 SkullBlockEntity.updateGameprofile 异步补全；authlib-injector 皮肤站的客户端同样能拉到。
// 拉不到就退回默认的 Steve / Alex；要访问网络，结果按 UUID 缓存。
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
                return info.getSkinLocation();
            }
        }
        ResourceLocation cached = CACHE.get(uuid);
        if (cached != null) {
            return cached;
        }
        if (!name.isEmpty() && PENDING.add(uuid)) {
            GameProfile profile = new GameProfile(uuid, name);
            SkullBlockEntity.updateGameprofile(profile, filled -> {
                // 回调在主线程；补全失败时 filled 就是原来那个没有材质的 profile，取默认皮肤
                CACHE.put(uuid, minecraft.getSkinManager().getInsecureSkinLocation(filled));
                PENDING.remove(uuid);
            });
        }
        return DefaultPlayerSkin.getDefaultSkin(uuid);
    }
}
