package com.flameforge.albionmastery.platform.fabric;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.config.MasteryConfig;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 第一次起服时 COMMON 配置文件还不存在：配置库登记时先补出一份默认文件，加载回调里特化数值迁移又写一次，
 * 文件监视线程看到改动去读、去改正，和主线程随后那次保存在 Windows 上撞成「文件被另一进程占用」，登记直接抛出、起服失败。
 * 登记之前自己按规格写好一份（带当前的特化数值版本号），配置库读到的就是一份正确的文件，和第二次起服一样。
 */
public final class FabricConfigFiles {

    private FabricConfigFiles() {
    }

    public static void prepareCommon() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve(AmMod.MOD_ID + "-common.toml");
        if (Files.exists(file)) {
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            try (CommentedFileConfig config = CommentedFileConfig.builder(file, TomlFormat.instance())
                    .sync()
                    .preserveInsertionOrder()
                    .writingMode(WritingMode.REPLACE)
                    .build()) {
                MasteryConfig.COMMON_SPEC.correct(config);
                // 新装的服务器就是当前默认值，不用再走一遍「旧版本数值改回默认」
                config.set(MasteryConfig.COMMON.specBalanceVersion.getPath(), MasteryConfig.SPEC_BALANCE_VERSION);
                config.save();
            }
        } catch (Exception exception) {
            // 写不出来就交给配置库自己补，最坏是回到原来那样第一次起服失败
            AmMod.LOGGER.warn("无法预先生成配置文件 {}", file, exception);
        }
    }
}
