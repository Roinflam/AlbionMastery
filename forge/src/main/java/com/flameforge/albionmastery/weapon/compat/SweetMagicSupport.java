package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.platform.PlatformData;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import sweetmagic.api.emagic.SMElement;
import sweetmagic.api.iitem.IMagic;
import sweetmagic.api.iitem.IWand;
import sweetmagic.api.iitem.info.WandInfo;
import sweetmagic.init.entity.projectile.AbstractMagicShot;

import javax.annotation.Nullable;
import java.util.Locale;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;

// 卷轴是武器、法杖只是载体，练的是这张魔法不是这根杖；中圈按元素分，外圈是每张卷轴
// 弹体只带法杖不带卷轴，所以施法那一刻开一个窗口记下谁用哪张，这期间生成的弹体和召唤物打上持久数据标记；瞬发和领域类没有弹体，用窗口兜底，再不行按法杖当前选中的算
public final class SweetMagicSupport {

    private static final String TAG_MAGIC = "albionmastery_sm_magic";

    private static final String NAMESPACE = "sweetmagic";

    private static final String WAND_EXP = "exp";

    // 按线程存：单人游戏里客户端和服务端同进程，共用静态字段的话，服务端施法时客户端渲染线程读到的物品提示会变成缩放后的数值，还会两个线程碰同一份数据
    private static final ThreadLocal<Cast> WINDOW = new ThreadLocal<>();

    // wandExp：开窗口时法杖的升级经验；baseMF：卷轴缩放前的基础法力价，finishCast 靠它算该补多少经验
    private record Cast(Player player, @Nullable ResolvedWeapon weapon, ItemStack wand, int wandExp,
                        int baseMF) {
    }

    private SweetMagicSupport() {
    }

    public static boolean isMagic(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof IMagic;
    }

    public static boolean isWand(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof IWand;
    }

    @Nullable
    public static String typeOf(ItemStack stack) {
        if (!isMagic(stack)) {
            return null;
        }
        SMElement element = ((IMagic) stack.getItem()).getElement();
        return element == null ? null : element.name().toLowerCase(Locale.ROOT);
    }

    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        String type = typeOf(stack);
        if (type == null) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return null;
        }
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_SWEETMAGIC, id, type);
    }

    @Nullable
    public static ResolvedWeapon selectedMagic(Player player) {
        // 主手拿着剑、副手拿着法杖时，原版会把右键转给副手，施法用的是副手那根。
        // 只看主手的话，这种玩法下经验记错账、特化也按错的卷轴算
        ResolvedWeapon main = selectedMagic(player, player.getMainHandItem());
        return main != null ? main : selectedMagic(player, player.getOffhandItem());
    }

    @Nullable
    public static ResolvedWeapon selectedMagic(Player player, ItemStack wand) {
        ItemStack magic = selectedMagicStack(player, wand);
        return magic == null ? null : resolve(magic);
    }

    @Nullable
    public static ItemStack selectedMagicStack(Player player, ItemStack wand) {
        if (!isWand(wand)) {
            return null;
        }
        try {
            ItemStack magic = ((IWand) wand.getItem()).getSlotItem(player, new WandInfo(wand));
            return magic == null || magic.isEmpty() ? null : magic;
        } catch (Exception exception) {
            return null;
        }
    }

    public static void beginCast(Player player, ItemStack wand) {
        ItemStack magic = selectedMagicStack(player, wand);
        // 基础法力价要在开窗口之前读：窗口一开，SweetMagicCostMixin 就会把 getUseMF 改成缩放后的值
        WINDOW.set(new Cast(player, magic == null ? null : resolve(magic), wand, wandExp(wand),
                baseUseMF(magic)));
    }

    private static int baseUseMF(@Nullable ItemStack magic) {
        if (magic == null || !isMagic(magic)) {
            return 0;
        }
        try {
            return Math.max(0, ((IMagic) magic.getItem()).getUseMF());
        } catch (Exception exception) {
            return 0;
        }
    }

    // 省蓝的特化改的是卷轴的基础法力价，而法杖的升级经验正好按它算（基础法力 ÷ 10），不补的话省蓝的人升级也跟着变慢、加价的白赚经验
    // 所以先把经验补回原样再关窗口
    public static void finishCast() {
        Cast cast = WINDOW.get();
        WINDOW.remove();
        if (cast == null || cast.weapon() == null || cast.wand().isEmpty() || cast.baseMF() <= 0) {
            return;
        }
        double factor = SpecializationEffects.forWeapon(cast.player(), cast.weapon()).manaCost();
        if (factor <= 0.0D || factor == 1.0D || !Double.isFinite(factor)) {
            return;
        }
        CompoundTag tag = cast.wand().getTag();
        if (tag == null || !tag.contains(WAND_EXP)) {
            return;
        }
        int gained = tag.getInt(WAND_EXP) - cast.wandExp();
        // 只补「这一发涨了多少」；升级那一下经验会被清零倒扣，那种情况不碰
        if (gained <= 0) {
            return;
        }
        // 法杖经验 = (法力价/10 + 卷轴自带的 addExp) × 增经倍率，只有法力价那一项被缩放过
        // 只按 1 倍增经还原，增经药水之类会剩一点残差，方向仍对（少补不多补）；按比例除整块会连 addExp 一起砍，提升阶位的卷轴经验全来自 addExp，等于白扣
        int restored = cast.baseMF() / 10 - Math.max(0, (int) Math.round(cast.baseMF() * factor)) / 10;
        if (restored == 0) {
            return;
        }
        tag.putInt(WAND_EXP, Math.max(0, tag.getInt(WAND_EXP) + restored));
    }

    private static int wandExp(ItemStack wand) {
        CompoundTag tag = wand.getTag();
        return tag == null ? 0 : tag.getInt(WAND_EXP);
    }

    public static void endCast() {
        WINDOW.remove();
    }

    @Nullable
    public static Player castingPlayer() {
        Cast cast = WINDOW.get();
        return cast == null ? null : cast.player();
    }

    @Nullable
    public static ResolvedWeapon castingWeapon(@Nullable Entity player) {
        Cast cast = WINDOW.get();
        return cast != null && player != null && player == cast.player() ? cast.weapon() : null;
    }

    public static void tagProjectile(Entity entity, ResolvedWeapon weapon) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", weapon.weaponId().toString());
        tag.putString("type", weapon.type());
        PlatformData.get().entityData(entity).put(TAG_MAGIC, tag);
    }

    @Nullable
    public static ResolvedWeapon fromProjectile(@Nullable Entity entity) {
        if (entity == null) {
            return null;
        }
        CompoundTag data = PlatformData.get().entityData(entity);
        if (!data.contains(TAG_MAGIC)) {
            return null;
        }
        CompoundTag tag = data.getCompound(TAG_MAGIC);
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("id"));
        String type = tag.getString("type");
        if (id == null || type.isEmpty()) {
            return null;
        }
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_SWEETMAGIC, id, type);
    }

    public static boolean isMagicDamage(DamageSource source) {
        if (source.getDirectEntity() instanceof AbstractMagicShot) {
            return true;
        }
        // 领域、持续伤害这些没有弹体，按伤害类型的命名空间认
        return source.typeHolder().unwrapKey()
                .map(key -> NAMESPACE.equals(key.location().getNamespace()))
                .orElse(false);
    }

    @Nullable
    public static ResolvedWeapon weaponFor(Player player, DamageSource source) {
        Entity direct = source.getDirectEntity();
        ResolvedWeapon tagged = fromProjectile(direct);
        if (tagged != null) {
            return tagged;
        }
        // 召唤物打出来的东西：标记记在召唤物身上，弹体自己没有
        if (direct instanceof net.minecraft.world.entity.projectile.Projectile projectile) {
            tagged = fromProjectile(projectile.getOwner());
            if (tagged != null) {
                return tagged;
            }
        }
        ResolvedWeapon casting = castingWeapon(player);
        if (casting != null) {
            return casting;
        }
        // 最后才退回「法杖当前选中的那张」：这一条会在放完之后切卷轴时记错账，只当兜底
        return selectedMagic(player);
    }
}
