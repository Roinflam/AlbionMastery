package com.flameforge.albionmastery.compat.superbwarfare;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.flameforge.albionmastery.platform.PlatformData;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

// Pre 到 Post 之间记着谁拿哪把枪在开火；窗口里进世界、主人是开枪者的投射物打上标记（随实体存盘），之后的命中、爆炸都认得出枪
// 载具里开火也开窗口但不记武器，这期间的弹丸不打标记：载具开火不算专精
// shootBullet 失败时不发 Post，窗口会留下来，所以只在开的那个 tick 里有效，下一次开火或过了 tick 就作废；窗口按线程一份
public final class SuperbWarfareShots {

    private static final String TAG = "albionmastery.superbwarfare_gun";

    private static final ThreadLocal<ArrayDeque<Window>> WINDOWS = ThreadLocal.withInitial(() -> new ArrayDeque<>(4));
    // 最近一次用载具武器开火的 tick；炮弹、火箭飞得久，打死东西时窗口早关了
    private static final Map<ServerPlayer, Integer> LAST_VEHICLE_SHOT = Collections.synchronizedMap(new WeakHashMap<>());
    private static final int VEHICLE_KILL_TICKS = 600;

    private SuperbWarfareShots() {
    }

    // weapon 为 null 是载具开火
    private record Window(ServerPlayer shooter, @Nullable ResolvedWeapon weapon, GunData data, int tick) {
    }

    public static void onShootPre(@Nullable Entity shooter, GunData data) {
        if (!(shooter instanceof ServerPlayer player) || player.server == null) {
            return;
        }
        boolean vehicle = SuperbWarfareSupport.isVehicleGun(data);
        ResolvedWeapon weapon = vehicle ? null : SuperbWarfareSupport.resolve(data.stack);
        int tick = player.server.getTickCount();
        if (vehicle) {
            LAST_VEHICLE_SHOT.put(player, tick);
        }
        WINDOWS.get().removeIf(w -> w.tick != tick);
        WINDOWS.get().push(new Window(player, weapon, data, tick));
    }

    public static void onShootPost(@Nullable Entity shooter, GunData data) {
        for (Iterator<Window> it = WINDOWS.get().iterator(); it.hasNext(); ) {
            Window window = it.next();
            if (window.data == data && window.shooter == shooter) {
                it.remove();
                return;
            }
        }
    }

    @Nullable
    private static Window open(Entity shooter) {
        for (Window window : WINDOWS.get()) {
            if (window.shooter == shooter && window.shooter.server != null
                    && window.tick == window.shooter.server.getTickCount()) {
                return window;
            }
        }
        return null;
    }

    /** 实体刚进世界（不含从存档读出来的）。 */
    public static void onEntityJoin(Entity entity) {
        if (WINDOWS.get().isEmpty() || !(entity instanceof Projectile projectile)) {
            return;
        }
        Entity owner = projectile.getOwner();
        if (owner == null) {
            return;
        }
        Window window = open(owner);
        if (window != null && window.weapon != null) {
            tag(entity, window.weapon);
        }
    }

    public static boolean inWindow(Entity shooter) {
        return open(shooter) != null;
    }

    @Nullable
    public static ResolvedWeapon windowWeapon(Entity shooter) {
        Window window = open(shooter);
        return window == null ? null : window.weapon;
    }

    /** 坐在载具上、最近用载具武器开过火：这时打死的多半是载具武器打的，手上的枪不拿击杀经验。 */
    public static boolean firingFromVehicle(ServerPlayer player) {
        Integer last = LAST_VEHICLE_SHOT.get(player);
        return last != null && player.isPassenger() && player.server != null
                && player.server.getTickCount() - last <= VEHICLE_KILL_TICKS;
    }

    private static void tag(Entity entity, ResolvedWeapon weapon) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", weapon.weaponId().toString());
        tag.putString("type", weapon.type());
        PlatformData.get().entityData(entity).put(TAG, tag);
    }

    @Nullable
    public static ResolvedWeapon fromTag(@Nullable Entity entity) {
        if (entity == null) {
            return null;
        }
        CompoundTag data = PlatformData.get().entityData(entity);
        if (!data.contains(TAG)) {
            return null;
        }
        CompoundTag tag = data.getCompound(TAG);
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("id"));
        String type = tag.getString("type");
        if (id == null || type.isEmpty()) {
            return null;
        }
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, id, type);
    }

    public static void clear() {
        WINDOWS.get().clear();
        LAST_VEHICLE_SHOT.clear();
    }
}
