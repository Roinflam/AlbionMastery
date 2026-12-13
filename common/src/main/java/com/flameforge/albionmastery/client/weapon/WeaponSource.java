package com.flameforge.albionmastery.client.weapon;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

// 纯展示节点，不参与任何加成计算；带等级的是它下面的总体节点（overallKey）。
public final class WeaponSource {

    private final String id;

    private final String overallKey;

    private final Component displayName;

    private final List<WeaponTypeGroup> types = new ArrayList<>();

    private List<WeaponEntry> flattened;

    public WeaponSource(String id, String overallKey, Component displayName) {
        this.id = id;
        this.overallKey = overallKey;
        this.displayName = displayName;
    }

    public String id() {
        return this.id;
    }

    public String overallKey() {
        return this.overallKey;
    }

    public Component displayName() {
        return this.displayName;
    }

    public List<WeaponTypeGroup> types() {
        return this.types;
    }

    public List<WeaponEntry> allWeapons() {
        if (this.flattened == null) {
            List<WeaponEntry> all = new ArrayList<>();
            for (WeaponTypeGroup group : this.types) {
                all.addAll(group.weapons());
            }
            this.flattened = List.copyOf(all);
        }
        return this.flattened;
    }

    public int weaponCount() {
        int total = 0;
        for (WeaponTypeGroup group : this.types) {
            total += group.weapons().size();
        }
        return total;
    }
}
