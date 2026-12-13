package com.flameforge.albionmastery.weapon.source;

import javax.annotation.Nullable;

// Mixin 插件阶段也要能答，所以实现里不能加载模组的类，只能查模组文件和类文件在不在
public interface SourceEnvironment {

    @Nullable
    String modVersion(String modId);

    boolean hasClassFile(String modId, String className);

    default String platform() {
        return "neoforge";
    }
}
