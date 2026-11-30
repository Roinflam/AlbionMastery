package com.flameforge.albionmastery.weapon.source;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.Optional;

/**
 * 闸门的 Fabric 实现。Mixin 插件阶段和主入口都会用，只查模组清单和 jar 里的文件，不加载类。
 */
public final class SourceGateFabric implements SourceEnvironment {

    public static final SourceGateFabric INSTANCE = new SourceGateFabric();

    // 规则表里的 modid 按 Forge 写；Fabric 版改了名的在这里对上
    private static final Map<String, String> FABRIC_MOD_IDS = Map.of(
            SourceGateRules.PLAYER_ANIMATOR, "player-animator");

    private SourceGateFabric() {
    }

    public static void install() {
        SourceGate.install(INSTANCE);
    }

    /** 给闸门按平台分版本下限用。 */
    public String platform() {
        return "fabric";
    }

    @Nullable
    @Override
    public String modVersion(String modId) {
        return container(modId).map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse(null);
    }

    @Override
    public boolean hasClassFile(String modId, String className) {
        try {
            return container(modId).flatMap(c -> c.findPath(className.replace('.', '/') + ".class")).isPresent();
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private static Optional<ModContainer> container(String modId) {
        FabricLoader loader = FabricLoader.getInstance();
        Optional<ModContainer> found = loader.getModContainer(modId);
        String alias = FABRIC_MOD_IDS.get(modId);
        return found.isPresent() || alias == null ? found : loader.getModContainer(alias);
    }
}
