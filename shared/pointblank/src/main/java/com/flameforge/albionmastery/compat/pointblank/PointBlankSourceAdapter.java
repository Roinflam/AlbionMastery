package com.flameforge.albionmastery.compat.pointblank;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.Attribution;
import com.flameforge.albionmastery.weapon.source.HitContext;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

public final class PointBlankSourceAdapter implements SourceAdapter {

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_POINTBLANK_GUN;
    }

    // 它的枪只继承 Item，谁都不会先认走；排在原版近战、弓弩之前，服主把枪登记成近战也照样归枪
    @Override
    public int order() {
        return 150;
    }

    // 调用记录一类：要先于按「亲手挥砍 + 主手」认的原版近战（700），也先于弓弩（500）
    @Override
    public int attributeOrder() {
        return 460;
    }

    @Nullable
    @Override
    public ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack) {
        return PointBlankSupport.resolve(stack);
    }

    @Override
    public String catalogName() {
        return "Point Blank";
    }

    @Override
    public void catalog(MinecraftServer server, boolean splitMeleeByPack, List<WeaponCatalog.Entry> out) {
        PointBlankSupport.catalog(out);
    }

    @Nullable
    @Override
    public Attribution attribute(HitContext hit) {
        return PointBlankCombat.attribute(hit);
    }

    @Override
    public boolean claimsExclusively(HitContext hit) {
        return attribute(hit) != null;
    }

    // 加伤、命中经验在它调 hurt 的地方做，平台的受伤事件里没有本来源的处理器；这里只给别的处理器判归属用
    @Override
    public boolean handles(HitContext hit) {
        return PointBlankCombat.handles(hit);
    }
}
