package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import me.xjqsh.lrtactical.api.LrTacticalAPI;
import me.xjqsh.lrtactical.api.item.IMeleeWeapon;
import me.xjqsh.lrtactical.item.index.MeleeWeaponIndex;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

// 可选依赖，直接引用它的类，调用方必须先确认已安装（见 WeaponResolver），否则类加载阶段就抛 NoClassDefFoundError
public final class LrTacticalSupport {

    // 刀包索引里的 type 是 lrtactical:normal 这类行为类型（决定判定形状与特效），不是匕首 / 长刀这种武器分类
    // 拿来分层没有意义，所以近战统一归一个类型
    public static final String TYPE_MELEE = "melee";

    private LrTacticalSupport() {
    }

    @Nullable
    public static ResourceLocation meleeId(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        // 用 instanceof 判定而不是 IMeleeWeapon.of()，避免依赖其对非近战物品的返回约定
        if (!(stack.getItem() instanceof IMeleeWeapon meleeWeapon)) {
            return null;
        }
        ResourceLocation id = meleeWeapon.getId(stack);
        if (id == null || id.getPath().isEmpty() || IMeleeWeapon.EMPTY.equals(id)) {
            return null;
        }
        return id;
    }

    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack, boolean splitByPack) {
        ResourceLocation id = meleeId(stack);
        if (id == null) {
            return null;
        }
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, id, typeOf(id, splitByPack));
    }

    // 拆分开启时用刀包命名空间当类型，和拔刀剑的附属包一个口径；关闭时共用 TYPE_MELEE，是旧行为
    // 两端必须一致：服务端用它算经验键，客户端用它建专精树，所以拆分开关走服务端下发的配置快照，不读各端本地配置
    public static String typeOf(ResourceLocation id, boolean splitByPack) {
        if (!splitByPack) {
            return TYPE_MELEE;
        }
        String namespace = id.getNamespace();
        return namespace.isBlank() ? TYPE_MELEE : namespace;
    }

    // 刀包索引走通用资源管理器，专用服务端上也有
    public static void catalog(List<WeaponCatalog.Entry> out, boolean splitByPack) {
        for (MeleeWeaponIndex<?> index : LrTacticalAPI.getMeleeIndexes()) {
            if (index == null) {
                continue;
            }
            ResourceLocation id = index.getId();
            if (id == null || id.getPath().isEmpty() || IMeleeWeapon.EMPTY.equals(id)) {
                continue;
            }
            ResolvedWeapon weapon = ResolvedWeapon.of(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, id,
                    typeOf(id, splitByPack));
            out.add(new WeaponCatalog.Entry(weapon, () -> {
                ItemStack stack = index.createItemStack();
                return stack == null ? List.of() : List.of(stack);
            }));
        }
    }
}
