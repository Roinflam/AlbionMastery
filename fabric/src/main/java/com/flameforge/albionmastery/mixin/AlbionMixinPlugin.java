package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.weapon.source.SourceGateFabric;
import com.flameforge.albionmastery.weapon.source.SourceGateMixins;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * 按来源闸门决定每个 Mixin 要不要应用，和 Forge 版同包同名：shared 的 Mixin 配置同时打进两个平台的 jar，
 * 配置里的插件名只能写一个。这时模组还没初始化，闸门只查模组清单和类文件。
 */
public final class AlbionMixinPlugin implements IMixinConfigPlugin {

    @Override
    public void onLoad(String mixinPackage) {
        SourceGateFabric.install();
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
