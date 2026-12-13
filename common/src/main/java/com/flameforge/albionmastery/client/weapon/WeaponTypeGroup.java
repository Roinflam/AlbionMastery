package com.flameforge.albionmastery.client.weapon;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

// 类型取自 TACZ 枪械索引的 type 字段（步枪、狙击、霰弹、冲锋枪、机枪、手枪、火箭筒），也是创造栏分页用的那套。
// 枪包要在创造栏里正常显示都必须填它，所以跨枪包通用，不用为哪个包单独适配。
// 近战武器统一归为一个类型。
public final class WeaponTypeGroup {

    private final String key;

    private final String type;

    private final Component displayName;

    private final List<WeaponEntry> weapons = new ArrayList<>();

    public WeaponTypeGroup(String key, String type, Component displayName) {
        this.key = key;
        this.type = type;
        this.displayName = displayName;
    }

    public String key() {
        return this.key;
    }

    public String type() {
        return this.type;
    }

    public Component displayName() {
        return this.displayName;
    }

    public List<WeaponEntry> weapons() {
        return this.weapons;
    }
}
