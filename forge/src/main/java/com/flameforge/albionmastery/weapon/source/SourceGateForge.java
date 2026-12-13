package com.flameforge.albionmastery.weapon.source;

import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.LoadingModList;
import net.minecraftforge.fml.loading.moddiscovery.ModFileInfo;
import net.minecraftforge.forgespi.language.IModInfo;

import javax.annotation.Nullable;
import java.nio.file.Files;
import java.nio.file.Path;

// 只用 FMLLoader.getLoadingModList()，Mixin 插件阶段和模组构造阶段都能用，两边看到同一份模组清单
public final class SourceGateForge implements SourceEnvironment {

    public static final SourceGateForge INSTANCE = new SourceGateForge();

    private SourceGateForge() {
    }

    public static void install() {
        SourceGate.install(INSTANCE);
    }

    @Nullable
    @Override
    public String modVersion(String modId) {
        ModFileInfo file = fileOf(modId);
        if (file == null) {
            return null;
        }
        // 一个 jar 可以带好几个 modid，按 modid 找那一项，不能直接取第一项
        for (IModInfo info : file.getMods()) {
            if (modId.equals(info.getModId())) {
                return info.getVersion().toString();
            }
        }
        return null;
    }

    @Override
    public boolean hasClassFile(String modId, String className) {
        ModFileInfo file = fileOf(modId);
        if (file == null) {
            return false;
        }
        try {
            Path path = file.getFile().findResource(className.replace('.', '/') + ".class");
            return Files.exists(path);
        } catch (RuntimeException exception) {
            return false;
        }
    }

    @Nullable
    private static ModFileInfo fileOf(String modId) {
        LoadingModList list = FMLLoader.getLoadingModList();
        return list == null ? null : list.getModFileById(modId);
    }
}
