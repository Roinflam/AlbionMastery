package com.flameforge.albionmastery.event.damage;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

// 取消或改到 0 及以下，这一下不扣血，本次的 LivingDamageEvent 也不再发（同 1.20.1 在这里直接返回）；isInvulnerableTo 为真时不发
// 只给本模组自己的监听用，不作为对外接口
public class LivingHurtEvent extends LivingEvent implements ICancellableEvent {

    private final DamageSource source;
    private float amount;

    public LivingHurtEvent(LivingEntity entity, DamageSource source, float amount) {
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
