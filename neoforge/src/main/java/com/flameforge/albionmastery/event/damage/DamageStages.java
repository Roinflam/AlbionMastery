package com.flameforge.albionmastery.event.damage;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;

import java.util.Collections;
import java.util.Set;
import java.util.Stack;
import java.util.WeakHashMap;

// 在原版 actuallyHurt 里 1.20.1 Forge 发受伤 / 伤害事件的位置，用 Mixin 发本模组自己的两个同名事件，监听只换 import；不用 NeoForge 自带的：LivingIncomingDamageEvent 在盾牌、冰冻、无敌帧之前，LivingDamageEvent.Pre 不能取消、Post 只读
// 数取自 hurt 里压的栈顶 DamageContainer 的 newDamage，改过的写回；取消或数 ≤ 0 时把它设 0 并按引用记进跳过表，不取消原版后面的流程（会吞掉别的模组的事件），伤害阶段见到就移除并返回、不再发本模组的事件
// 跳过表用弱引用：别的模组取消回调时伤害阶段走不到，条目会留下，容器拽着攻击者和世界；容器没重写 equals / hashCode，按引用比。不用实体字段：两阶段之间别的模组的 Pre 里再打一下会覆盖。只在服务端线程读写
// 监听器里对同一目标再 hurt 一下而被别的模组取消时，NeoForge 不弹容器，会漏在栈顶，所以发事件前记栈深、发完弹掉多出来的
public final class DamageStages {

    private static final Set<DamageContainer> SKIP_DAMAGE_STAGE =
            Collections.newSetFromMap(new WeakHashMap<DamageContainer, Boolean>());

    private DamageStages() {
    }

    // 注入点在 actuallyHurt 自己的 isInvulnerableTo 判断之前，1.20.1 的事件在判断里面，所以这里先判一次；栈空（别的模组绕过 hurt 直接调）时也不发
    // 进来的数是 0（盾全挡）也照发：1.20.1 盾全挡后照样调 actuallyHurt，onLivingHurt 不看数
    public static void hurt(LivingEntity entity, DamageSource source, Stack<DamageContainer> containers) {
        if (containers.isEmpty() || entity.isInvulnerableTo(source)) {
            return;
        }
        DamageContainer container = containers.peek();
        int depth = containers.size();
        LivingHurtEvent event = NeoForge.EVENT_BUS.post(new LivingHurtEvent(entity, source, container.getNewDamage()));
        dropLeaked(containers, depth);
        if (event.isCanceled() || event.getAmount() <= 0.0F) {
            container.setNewDamage(0.0F);
            SKIP_DAMAGE_STAGE.add(container);
            return;
        }
        container.setNewDamage(event.getAmount());
    }

    // 数为 0 也发，取消视为 0；结果写回容器，原版下一行就按它扣血
    public static void damage(LivingEntity entity, DamageSource source, Stack<DamageContainer> containers) {
        if (containers.isEmpty()) {
            return;
        }
        DamageContainer container = containers.peek();
        if (SKIP_DAMAGE_STAGE.remove(container)) {
            return;
        }
        int depth = containers.size();
        LivingDamageEvent event = NeoForge.EVENT_BUS.post(new LivingDamageEvent(entity, source, container.getNewDamage()));
        dropLeaked(containers, depth);
        container.setNewDamage(event.isCanceled() ? 0.0F : event.getAmount());
    }

    private static void dropLeaked(Stack<DamageContainer> containers, int depth) {
        while (containers.size() > depth) {
            containers.pop();
        }
    }
}
