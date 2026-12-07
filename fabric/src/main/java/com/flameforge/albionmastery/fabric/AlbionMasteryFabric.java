package com.flameforge.albionmastery.fabric;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.compat.bettercombat.BetterCombatRegistration;
import com.flameforge.albionmastery.compat.ftbquests.FtbQuestsCompat;
import com.flameforge.albionmastery.compat.pointblank.PointBlankRegistration;
import com.flameforge.albionmastery.compat.simplyswords.SimplySwordsRegistration;
import com.flameforge.albionmastery.compat.slashblade.SlashBladeRegistration;
import com.flameforge.albionmastery.compat.spellengine.SpellEngineRegistration;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareRegistration;
import com.flameforge.albionmastery.compat.tacz.TaczRegistration;
import com.flameforge.albionmastery.compat.tinkers.TinkersRegistration;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.MasteryConfigEvents;
import com.flameforge.albionmastery.fabric.compat.TaczFabricRegistration;
import com.flameforge.albionmastery.fabric.compat.SlashBladeFabricRegistration;
import com.flameforge.albionmastery.mastery.rank.MasteryRankTracker;
import com.flameforge.albionmastery.network.NetworkHandler;
import com.flameforge.albionmastery.platform.fabric.FabricConfigBackups;
import com.flameforge.albionmastery.platform.fabric.FabricConfigFiles;
import com.flameforge.albionmastery.platform.fabric.FabricPlatform;
import com.flameforge.albionmastery.platform.fabric.FabricPlatformAttributes;
import com.flameforge.albionmastery.weapon.source.SourceGateFabric;
import com.flameforge.albionmastery.weapon.source.SourceGateNotice;
import fuzs.forgeconfigapiport.api.config.v2.ForgeConfigRegistry;
import fuzs.forgeconfigapiport.api.config.v2.ModConfigEvents;
import net.fabricmc.api.ModInitializer;
import net.minecraftforge.fml.config.ModConfig;

/** 先后照 Forge 版的模组构造：闸门、配置、属性、网络、各来源登记，最后挂回调。 */
public final class AlbionMasteryFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        SourceGateFabric.install();
        FabricPlatform.trackServer();

        // 配置库登记时当场读文件，回调要先挂；CLIENT 那份只在客户端入口登记
        FabricConfigBackups.snapshot();
        FabricConfigFiles.prepareCommon();
        ModConfigEvents.loading(AmMod.MOD_ID).register(config -> {
            if (config.getSpec() == MasteryConfig.COMMON_SPEC) {
                MasteryConfigEvents.onCommonLoaded();
            }
        });
        ModConfigEvents.reloading(AmMod.MOD_ID).register(config -> {
            if (config.getSpec() == MasteryConfig.COMMON_SPEC) {
                MasteryConfigEvents.onCommonReloaded();
            }
        });
        ForgeConfigRegistry.INSTANCE.register(AmMod.MOD_ID, ModConfig.Type.COMMON, MasteryConfig.COMMON_SPEC);

        FabricPlatformAttributes.register();
        FabricItems.register();
        NetworkHandler.register();
        // 进服提示由 FabricEvents 的 JOIN 调
        SourceGateNotice.logUnsupported();

        // Fabric 的入口在主线程上依次跑，任务类型直接在这里登记；recheck 自己判 FTB 任务启没启用
        MasteryRankTracker.setQuestRechecker(FtbQuestsCompat::recheck);
        FtbQuestsCompat.registerTaskType();
        // 两个平台都有的来源，登记在 shared/<来源>/ 里，各自先问闸门
        SpellEngineRegistration.register();
        SimplySwordsRegistration.register();
        BetterCombatRegistration.register();
        TaczRegistration.register();
        TaczFabricRegistration.register();
        PointBlankRegistration.register();
        TinkersRegistration.register();
        SlashBladeRegistration.register();
        SlashBladeFabricRegistration.register();
        SuperbWarfareRegistration.register();

        FabricEvents.register();
    }
}
