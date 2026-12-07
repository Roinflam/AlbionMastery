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

/**
 * 武器专精系统主类。
 *
 * <p>当前阶段只接入 TACZ 枪械（含全部枪包）：
 * <ul>
 *     <li>启动后自动枚举所有已安装枪包中的枪械，按枪包命名空间归为「大类」</li>
 *     <li>大类专精每级为该大类全部武器提供伤害加成</li>
 *     <li>单件武器专精每级为自身提供更高加成，并为同大类其它武器提供少量加成</li>
 *     <li>按 B 打开由中心向外扩散的专精节点界面</li>
 * </ul>
 *
 * <p>近战附属（lrtactical）与拔刀剑将以相同的 Provider 机制接入，
 * 见 {@code client.weapon.IWeaponProvider}。
 */
@Mod(AlbionMastery.MOD_ID)
public class AlbionMastery {

    /** 模组 ID。 */
    public static final String MOD_ID = AmMod.MOD_ID;

    /** 日志。 */
    public static final Logger LOGGER = AmMod.LOGGER;

    /**
     * 模组构造：注册配置与网络通道。
     */
    public AlbionMastery() {
        SourceGateForge.install();
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ForgeConfigs.register(modBus);

        // 模组列表里的配置按钮（Cloth Config 界面）；界面类引用客户端类，专用服务端不加载
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> com.flameforge.albionmastery.client.screen.MasteryConfigScreen::register);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> com.flameforge.albionmastery.entry.forge.ForgeClientEvents::init);

        ForgePlatformAttributes.register(modBus);
        ForgeItems.register(modBus);
        NetworkHandler.register();
        // 可选来源装没装、版本支不支持都问闸门；处理器的方法签名里有对应模组的事件类，
        // 没启用的来源不能让事件总线去反射它们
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
        // 两个平台都有的来源，登记在 shared/<来源>/ 里
        SpellEngineRegistration.register();
        SimplySwordsRegistration.register();
        BetterCombatRegistration.register();
        com.flameforge.albionmastery.compat.tacz.TaczRegistration.register();
        PointBlankRegistration.register();
        SuperbWarfareRegistration.register();

        // 开发环境专用：强制加载全部 Mixin 目标，核对注入器有没有打上（打包后的 jar 里不登记）
        if (!FMLLoader.isProduction()) {
            DevMixinAudit.register();
        }
    }
}
