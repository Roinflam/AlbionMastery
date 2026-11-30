package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.weapon.source.SourceGateNeoForge;
import com.flameforge.albionmastery.weapon.source.SourceGateMixins;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * 按来源闸门决定每个 Mixin 要不要应用。各来源的 Mixin 配置共用这一个插件。
 *
 * <p>这时模组还没构造，闸门只查模组清单和类文件，不加载任何类：探测的类要是别的模组的 Mixin 目标，
 * 提前加载会让那边的配置启动失败。判断逻辑放在 Mixin 包外的 {@link SourceGateMixins}。
 */
public final class AlbionMixinPlugin implements IMixinConfigPlugin {

    @Override
    public void onLoad(String mixinPackage) {
        SourceGateNeoForge.install();
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return SourceGateMixins.shouldApply(targetClassName, mixinClassName);
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName,
                         IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName,
                          IMixinInfo mixinInfo) {
    }
}
