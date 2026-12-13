package com.flameforge.albionmastery.client.weapon;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class WeaponCategory {

    private final String key;

    private final String providerId;

    private final String namespace;

    private final Component displayName;

    private final List<WeaponEntry> weapons = new ArrayList<>();

    public WeaponCategory(String key, String providerId, String namespace, Component displayName) {
        this.key = key;
        this.providerId = providerId;
        this.namespace = namespace;
        this.displayName = displayName;
    }

    public String key() {
        return this.key;
    }

    public String providerId() {
        return this.providerId;
    }

    public String namespace() {
        return this.namespace;
    }

    public Component displayName() {
        return this.displayName;
    }

    public List<WeaponEntry> weapons() {
        return this.weapons;
    }
}
