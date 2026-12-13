package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.client.ClientMasteryCache;
import com.flameforge.albionmastery.client.MasteryClientBonus;
import com.flameforge.albionmastery.client.MasteryFlair;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tacz.guns.client.tooltip.ClientGunTooltip;
import com.tacz.guns.item.GunTooltipPart;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.util.AttachmentDataUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

// TACZ 的枪械提示是自绘的：getText() 算好，renderText() 用手动累加的 Y 逐行画，getHeight() 写死高度；在伤害下面插一行要三处一起动
// （算内容并撑宽、高度加 10、画完伤害后 Y 再推 10）。renderText() 那处用 @ModifyVariable 改 Y（LVT 槽位 6，即开头的 yOffset = y），
// 切片从读 damage 字段开始、取其后第一次 drawInBatch，TACZ 在伤害前加行也不会错位；只在基础信息区块显示时才加，枪包用 hide flag 隐藏了它就没有伤害行可挂
// getHeight、renderText 是 ClientTooltipComponent 接口的方法，名字跟着映射走，所以全类不写 remap = false，只写 Mojang 名加完整描述符
@Mixin(value = ClientGunTooltip.class)
public abstract class ClientGunTooltipMixin {

    private static final int ALBIONMASTERY$LINE_HEIGHT = 10;

    // TACZ 画提示文字用的光照值，0xF000F0（GUI 满亮）
    private static final int ALBIONMASTERY$FULL_BRIGHT = 15728880;

    @Shadow
    @Final
    private ItemStack gun;

    @Shadow
    private int maxWidth;

    // 不给初始值：getText() 在 TACZ 的构造器里调，Mixin 合并字段初始化器有先后顺序的坑，直接依赖 Java 默认的 null 最稳
    // 为 null 表示这把枪没练过或伤害行不显示，什么都不画
    @Unique
    @Nullable
    private Component albionmastery$masteryLine;

    @Redirect(
            method = "getText()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tacz/guns/util/AttachmentDataUtils;getDamageWithAttachment"
                            + "(Lnet/minecraft/world/item/ItemStack;"
                            + "Lcom/tacz/guns/resource/pojo/data/gun/GunData;)D"
            ),
            require = 0,
            expect = 1
    )
    private double albionmastery$applyMasteryBonus(ItemStack stack, GunData gunData) {
        double base = AttachmentDataUtils.getDamageWithAttachment(stack, gunData);
        if (!MasteryConfig.CLIENT.overrideDamageDisplay.get()) {
            return base;
        }
        return base * MasteryClientBonus.multiplierFor(stack);
    }

    // 爆炸弹那一行写成「直击 + 爆炸 (爆炸)」，后半截也得乘，不然看着像溅射没吃到专精（服务端是乘了的）
    @ModifyExpressionValue(
            method = "getText()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tacz/guns/resource/pojo/data/gun/ExplosionData;getDamage()F"
            ),
            require = 0
    )
    private float albionmastery$applyExplosionBonus(float original) {
        if (!MasteryConfig.CLIENT.overrideDamageDisplay.get()) {
            return original;
        }
        return (float) (original * MasteryClientBonus.multiplierFor(this.gun));
    }

    @ModifyExpressionValue(
            method = "getText()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tacz/guns/util/AttachmentDataUtils;getAmmoCountWithAttachment"
                            + "(Lnet/minecraft/world/item/ItemStack;"
                            + "Lcom/tacz/guns/resource/pojo/data/gun/GunData;)I"
            ),
            require = 0,
            expect = 1
    )
    private int albionmastery$applyMagazineSpec(int original) {
        SpecializationValues values = SpecializationEffects.forStack(
                Minecraft.getInstance().player, this.gun);
        if (values.magazine() == 1.0D) {
            return original;
        }
        return Math.max(1, (int) Math.round(original * values.magazine()));
    }

    @Inject(method = "getText()V", at = @At("RETURN"), require = 0, expect = 1)
    private void albionmastery$buildMasteryLine(CallbackInfo callbackInfo) {
        this.albionmastery$masteryLine = null;
        if (!MasteryConfig.CLIENT.showMasteryTooltip.get()
                || !albionmastery$isPartShown(GunTooltipPart.BASE_INFO)) {
            return;
        }
        MasteryHelper.Bonus bonus = MasteryClientBonus.bonusFor(this.gun);
        // 没练过的枪什么都不加，别给一条全是 0 的字占地方
        if (bonus == null || (bonus.total() <= 0.0D && bonus.weaponLevel() <= 0)) {
            return;
        }

        MutableComponent line = MasteryFlair.titleLine(bonus, ClientMasteryCache.snapshot().maxLevel);
        this.albionmastery$masteryLine = line;

        // 宽度是在 getText 里量好存起来的，新加的行更长就得把它顶上去，
        // 否则文字会画到背景框外面
        Font font = Minecraft.getInstance().font;
        this.maxWidth = Math.max(this.maxWidth, font.width(line));
    }

    @Inject(method = "getHeight()I", at = @At("RETURN"), cancellable = true, require = 0)
    private void albionmastery$extendHeight(CallbackInfoReturnable<Integer> callbackInfo) {
        if (this.albionmastery$masteryLine == null) {
            return;
        }
        callbackInfo.setReturnValue(callbackInfo.getReturnValueI() + ALBIONMASTERY$LINE_HEIGHT);
    }

    // 注入点在画伤害那次 drawInBatch 之后，此时 Y 还停在伤害行上，TACZ 自己的 += 10 要到返回后才执行，所以返回 y + 10，后面的穿甲、爆头、移速自然排到这一行下面
    // 处理方法的参数在被改的变量后接目标方法的完整参数表，是 Mixin 自带的写法
    @ModifyVariable(
            method = "renderText(Lnet/minecraft/client/gui/Font;IILorg/joml/Matrix4f;"
                    + "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;)V",
            slice = @Slice(
                    from = @At(
                            value = "FIELD",
                            target = "Lcom/tacz/guns/client/tooltip/ClientGunTooltip;damage"
                                    + ":Lnet/minecraft/network/chat/MutableComponent;",
                            opcode = Opcodes.GETFIELD
                    )
            ),
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/Font;drawInBatch"
                            + "(Lnet/minecraft/network/chat/Component;FFIZ"
                            + "Lorg/joml/Matrix4f;"
                            + "Lnet/minecraft/client/renderer/MultiBufferSource;"
                            + "Lnet/minecraft/client/gui/Font$DisplayMode;II)I",
                    ordinal = 0,
                    shift = At.Shift.AFTER
            ),
            index = 6,
            require = 0
    )
    private int albionmastery$drawMasteryLine(int yOffset, Font font, int x, int y,
                                              Matrix4f matrix, MultiBufferSource.BufferSource buffer) {
        Component line = this.albionmastery$masteryLine;
        if (line == null) {
            return yOffset;
        }
        int lineY = yOffset + ALBIONMASTERY$LINE_HEIGHT;
        // 基础色给白色即可：这一行每一段都带自己的颜色，白色只是没颜色时的兜底
        font.drawInBatch(line, x, lineY, 0xFFFFFF, true, matrix, buffer,
                Font.DisplayMode.NORMAL, 0, ALBIONMASTERY$FULL_BRIGHT);
        return lineY;
    }

    // 和 TACZ 私有的 shouldShow 逻辑一样，自己写一遍是为了不 @Shadow 私有方法
    @Unique
    private boolean albionmastery$isPartShown(GunTooltipPart part) {
        return (GunTooltipPart.getHideFlags(this.gun) & part.getMask()) == 0;
    }
}
