package com.flameforge.albionmastery;

import com.flameforge.albionmastery.compat.bettercombat.BetterCombatRegistration;
import com.flameforge.albionmastery.compat.pointblank.PointBlankRegistration;
import com.flameforge.albionmastery.compat.simplyswords.SimplySwordsRegistration;
import com.flameforge.albionmastery.compat.spellengine.SpellEngineRegistration;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareRegistration;
import com.flameforge.albionmastery.dev.DevMixinAudit;
import com.flameforge.albionmastery.event.registration.ArsNouveauRegistration;
import com.flameforge.albionmastery.event.registration.FtbQuestsRegistration;
import com.flameforge.albionmastery.event.registration.IronsArtificeRegistration;
import com.flameforge.albionmastery.event.registration.IronsRegistration;
import com.flameforge.albionmastery.event.registration.LrTacticalRegistration;
import com.flameforge.albionmastery.event.registration.SlashBladeRegistration;
import com.flameforge.albionmastery.event.registration.TaczRegistration;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.platform.neoforge.MasteryCapability;
import com.flameforge.albionmastery.platform.neoforge.NeoForgeAmNet;
import com.flameforge.albionmastery.platform.neoforge.NeoForgeConfigs;
import com.flameforge.albionmastery.weapon.source.SourceGateNeoForge;
import com.flameforge.albionmastery.weapon.source.SourceGateNoticeNeoForge;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import com.flameforge.albionmastery.platform.neoforge.NeoForgePlatformAttributes;

@Mod(AlbionMastery.MOD_ID)
public class AlbionMastery {

    public static final String MOD_ID = AmMod.MOD_ID;

    public static final Logger LOGGER = AmMod.LOGGER;

    public AlbionMastery(IEventBus modBus, ModContainer container) {
        SourceGateNeoForge.install();
        NeoForgeConfigs.register(modBus, container);

        // 界面类引用客户端类，专用服务端不加载
        if (FMLEnvironment.dist == Dist.CLIENT) {
            com.flameforge.albionmastery.client.screen.MasteryConfigScreen.register();
            com.flameforge.albionmastery.entry.neoforge.NeoForgeClientEvents.init();
        }

        MasteryCapability.register(modBus);

        NeoForgePlatformAttributes.register(modBus);
        NeoForgeItems.register(modBus);
        NeoForgeAmNet.register(modBus);
        // 处理器的方法签名里有对应模组的事件类，没启用的来源不能让事件总线去反射它们
        SourceGateNoticeNeoForge.register();
        TaczRegistration.register();
        LrTacticalRegistration.register();
        SlashBladeRegistration.register();
        IronsRegistration.register();
        IronsArtificeRegistration.register();
        ArsNouveauRegistration.register();
        FtbQuestsRegistration.register(modBus);
        SpellEngineRegistration.register();
        SimplySwordsRegistration.register();
        BetterCombatRegistration.register();
        com.flameforge.albionmastery.compat.tacz.TaczRegistration.register();
        PointBlankRegistration.register();
        SuperbWarfareRegistration.register();

        // 强制加载全部 Mixin 目标，核对注入器有没有打上；打包后不登记
        if (Platform.get().isDevelopment()) {
            DevMixinAudit.register();
        }
    }
}
