package com.flameforge.albionmastery.fabric;

import com.flameforge.albionmastery.compat.bettercombat.BetterCombatRegistration;
import com.flameforge.albionmastery.compat.ftbquests.FtbQuestsCompat;
import com.flameforge.albionmastery.compat.pointblank.PointBlankRegistration;
import com.flameforge.albionmastery.compat.simplyswords.SimplySwordsRegistration;
import com.flameforge.albionmastery.compat.spellengine.SpellEngineRegistration;
import com.flameforge.albionmastery.compat.tacz.TaczRegistration;
import com.flameforge.albionmastery.mastery.rank.MasteryRankTracker;
import com.flameforge.albionmastery.network.NetworkHandler;
import com.flameforge.albionmastery.platform.fabric.FabricPlatform;
import com.flameforge.albionmastery.platform.fabric.FabricPlatformAttributes;
import com.flameforge.albionmastery.weapon.source.SourceGateFabric;
import net.fabricmc.api.ModInitializer;

/** 先后照 Forge 版的模组构造：闸门、配置、属性、网络、各来源登记，最后挂回调。 */
public final class AlbionMasteryFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        SourceGateFabric.install();
        FabricPlatform.trackServer();

        // TODO COMMON 配置：先挂 FCAP 的 loading / reloading 回调（判 COMMON_SPEC 后转调 MasteryConfigEvents），
        //  再登记配置；登记前做一次配置备份指纹检查。CLIENT 那份只在客户端入口登记

        FabricPlatformAttributes.register();
        NetworkHandler.register();
        // TODO 「装了但不支持」的来源：启动日志各写一行，管理员进服时提示一次（Forge 版是 SourceGateNotice）

        // Fabric 的入口在主线程上依次跑，任务类型直接在这里登记；recheck 自己判 FTB 任务启没启用
        MasteryRankTracker.setQuestRechecker(FtbQuestsCompat::recheck);
        FtbQuestsCompat.registerTaskType();
        // 两个平台都有的来源，登记在 shared/<来源>/ 里，各自先问闸门
        SpellEngineRegistration.register();
        SimplySwordsRegistration.register();
        BetterCombatRegistration.register();
        TaczRegistration.register();
        PointBlankRegistration.register();

        FabricEvents.register();
    }
}
