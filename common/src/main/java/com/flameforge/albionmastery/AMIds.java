package com.flameforge.albionmastery;

import net.minecraft.resources.ResourceLocation;

// 1.21 起 ResourceLocation 构造器不再公开，业务代码统一从这里建 ID；
// 1.20.1 分支有同名同签名的类，两边 cherry-pick 时调用处不会冲突。
public final class AMIds {

    private AMIds() {
    }

    public static ResourceLocation of(String path) {
        return ResourceLocation.fromNamespaceAndPath(AmMod.MOD_ID, path);
    }

    public static ResourceLocation of(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }

    public static ResourceLocation parse(String id) {
        return ResourceLocation.parse(id);
    }
}
