package com.flameforge.albionmastery;

import com.flameforge.albionmastery.compat.bettercombat.BetterCombatRegistration;
import com.flameforge.albionmastery.compat.pointblank.PointBlankRegistration;
import com.flameforge.albionmastery.compat.simplyswords.SimplySwordsRegistration;
import com.flameforge.albionmastery.compat.spellengine.SpellEngineRegistration;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareRegistration;
import com.flameforge.albionmastery.compat.tinkers.TinkersRegistration;
import com.flameforge.albionmastery.dev.DevMixinAudit;
import com.flameforge.albionmastery.platform.forge.ForgeConfigs;
import com.flameforge.albionmastery.event.registration.ArsNouveauRegistration;
import com.flameforge.albionmastery.event.registration.FtbQuestsRegistration;
import com.flameforge.albionmastery.event.registration.IronsArtificeRegistration;
import com.flameforge.albionmastery.event.registration.IronsRegistration;
import com.flameforge.albionmastery.event.registration.LrTacticalRegistration;
import com.flameforge.albionmastery.event.registration.SlashBladeRegistration;
import com.flameforge.albionmastery.event.registration.SweetMagicRegistration;
import com.flameforge.albionmastery.event.registration.TaczRegistration;
import com.flameforge.albionmastery.weapon.source.SourceGateForge;
import com.flameforge.albionmastery.weapon.source.SourceGateNoticeForge;
import com.flameforge.albionmastery.network.NetworkHandler;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLLoader;
import org.slf4j.Logger;
import com.flameforge.albionmastery.platform.forge.ForgePlatformAttributes;

@Mod(AlbionMastery.MOD_ID)
public class AlbionMastery {

    public static final String MOD_ID = AmMod.MOD_ID;

    public static final Logger LOGGER = AmMod.LOGGER;

    public AlbionMastery() {
        SourceGateForge.install();
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ForgeConfigs.register(modBus);

        // 界面类引用客户端类，专用服务端不加载
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> com.flameforge.albionmastery.client.screen.MasteryConfigScreen::register);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> com.flameforge.albionmastery.entry.forge.ForgeClientEvents::init);

        ForgePlatformAttributes.register(modBus);
        ForgeItems.register(modBus);
        NetworkHandler.register();
        // 处理器的方法签名里有对应模组的事件类，没启用的来源不能让事件总线去反射它们
        SourceGateNoticeForge.register();
        TaczRegistration.register();
        LrTacticalRegistration.register();
        SlashBladeRegistration.register();
        IronsRegistration.register();
        IronsArtificeRegistration.register();
        ArsNouveauRegistration.register();
        SweetMagicRegistration.register();
        TinkersRegistration.register();
        FtbQuestsRegistration.register();
        SpellEngineRegistration.register();
        SimplySwordsRegistration.register();
        BetterCombatRegistration.register();
        com.flameforge.albionmastery.compat.tacz.TaczRegistration.register();
        PointBlankRegistration.register();
        SuperbWarfareRegistration.register();

        // 强制加载全部 Mixin 目标，核对注入器有没有打上；打包后不登记
        if (!FMLLoader.isProduction()) {
            DevMixinAudit.register();
        }
    }
}
