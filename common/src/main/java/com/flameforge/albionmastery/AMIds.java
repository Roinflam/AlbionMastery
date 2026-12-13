package com.flameforge.albionmastery;

import net.minecraft.resources.ResourceLocation;

// 建 ID 都走这里：1.21.1 分支里 ResourceLocation 的构造器不公开，那边同名方法改用工厂方法。
public final class AMIds {

    private AMIds() {
    }

    public static ResourceLocation of(String path) {
        return new ResourceLocation(AmMod.MOD_ID, path);
    }

    public static ResourceLocation of(String namespace, String path) {
        return new ResourceLocation(namespace, path);
    }

    public static ResourceLocation parse(String id) {
        return new ResourceLocation(id);
    }
}
