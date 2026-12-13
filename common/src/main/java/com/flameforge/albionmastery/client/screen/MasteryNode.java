package com.flameforge.albionmastery.client.screen;

import com.flameforge.albionmastery.client.weapon.WeaponEntry;
import com.flameforge.albionmastery.client.weapon.WeaponSource;
import com.flameforge.albionmastery.client.weapon.WeaponTypeGroup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

// 坐标是图空间，以中心节点为原点，不受平移缩放影响；渲染时再换算成屏幕坐标
public final class MasteryNode {

    public enum Type {
        INFO,
        SOURCE,
        TYPE,
        WEAPON
    }

    public final Type type;

    public final double graphX;

    public final double graphY;

    public final double radius;

    @Nullable
    public final WeaponSource source;

    @Nullable
    public final WeaponTypeGroup typeGroup;

    @Nullable
    public final WeaponEntry weapon;

    @Nullable
    public final MasteryNode parent;

    public final float appearDelayMs;

    public float hoverAnim;

    // 一帧里连线、底板、光环、铭牌各问一次等级，每次是一次字符串键的哈希查表，
    // 几千个节点全在视野里就是几万次；缓存到帧结束
    public int cachedLevel;

    public int cachedLevelStamp = -1;

    private static final long ICON_CYCLE_MS = 1600L;

    public MasteryNode(Type type, double graphX, double graphY, double radius,
                       @Nullable WeaponSource source, @Nullable WeaponTypeGroup typeGroup,
                       @Nullable WeaponEntry weapon, @Nullable MasteryNode parent,
                       float appearDelayMs) {
        this.type = type;
        this.graphX = graphX;
        this.graphY = graphY;
        this.radius = radius;
        this.source = source;
        this.typeGroup = typeGroup;
        this.weapon = weapon;
        this.parent = parent;
        this.appearDelayMs = appearDelayMs;
    }

    public boolean hasMastery() {
        return this.type != Type.INFO;
    }

    @Nullable
    public String dataKey() {
        return switch (this.type) {
            case SOURCE -> this.source == null ? null : this.source.overallKey();
            case TYPE -> this.typeGroup == null ? null : this.typeGroup.key();
            case WEAPON -> this.weapon == null ? null : this.weapon.key();
            default -> null;
        };
    }

    public Component displayName() {
        return switch (this.type) {
            case INFO -> Component.translatable("gui.albionmastery.node.info");
            case SOURCE -> this.source == null ? Component.empty() : this.source.displayName();
            case TYPE -> this.typeGroup == null ? Component.empty() : this.typeGroup.displayName();
            case WEAPON -> this.weapon == null ? Component.empty() : this.weapon.displayName();
        };
    }

    // 上层节点没有自己的图标，在旗下武器的图标之间轮换；按自身键做相位偏移，免得全屏一起跳
    public ItemStack iconAt(long timeMs) {
        WeaponEntry entry = iconEntryAt(timeMs);
        return entry == null ? ItemStack.EMPTY : entry.icon();
    }

    // 画图标的地方要看这件武器是贴图图标还是物品图标，所以返回整个条目
    @Nullable
    public WeaponEntry iconEntryAt(long timeMs) {
        return switch (this.type) {
            case WEAPON -> this.weapon;
            case TYPE -> this.typeGroup == null
                    ? null : cycle(this.typeGroup.weapons(), timeMs, this.typeGroup.key());
            case SOURCE -> this.source == null
                    ? null : cycle(this.source.allWeapons(), timeMs, this.source.id());
            default -> null;
        };
    }

    @Nullable
    private static WeaponEntry cycle(List<WeaponEntry> weapons, long timeMs, String seed) {
        if (weapons.isEmpty()) {
            return null;
        }
        long step = timeMs / ICON_CYCLE_MS + Math.abs((long) seed.hashCode());
        return weapons.get((int) Math.floorMod(step, weapons.size()));
    }

    public String identity() {
        return switch (this.type) {
            case INFO -> "info";
            case SOURCE -> "source:" + (this.source == null ? "" : this.source.id());
            case TYPE -> "type:" + (this.typeGroup == null ? "" : this.typeGroup.key());
            case WEAPON -> "weapon:" + (this.weapon == null ? "" : this.weapon.key());
        };
    }
}
