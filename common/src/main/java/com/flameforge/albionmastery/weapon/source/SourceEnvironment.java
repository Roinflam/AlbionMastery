package com.flameforge.albionmastery.weapon.source;

import javax.annotation.Nullable;

/**
 * 闸门向平台问的两件事。Mixin 插件阶段也要能答，所以实现里不能加载模组的类，
 * 只能查模组文件和类文件在不在。
 */
public interface SourceEnvironment {

    /**
     * @return 这个 modid 的版本串；没装返回 null
     */
    @Nullable
    String modVersion(String modId);

    /**
     * 这个模组的 jar 里有没有这个类的类文件。只查文件，不定义类。
     */
    boolean hasClassFile(String modId, String className);

    /**
     * 规则里按平台分的版本区间用这个名字取，见 {@link SourceRule#supportsOn}。
     */
    default String platform() {
        return "neoforge";
    }
}
