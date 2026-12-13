package com.flameforge.albionmastery.event.damage;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

// 和 NeoForge 的 LivingDamageEvent（Pre / Post 的父类）同名，同一个文件两个都要用时写全名
// 只给本模组自己的监听用，不作为对外接口
public class LivingDamageEvent extends LivingEvent implements ICancellableEvent {

    private final DamageSource source;
    private float amount;

    public LivingDamageEvent(LivingEntity entity, DamageSource source, float amount) {
        super(entity);
        this.source = source;
        this.amount = amount;
    }

    public DamageSource getSource() {
        return source;
    }

    public float getAmount() {
        return amount;
    }

    public void setAmount(float amount) {
        this.amount = amount;
    }
}
