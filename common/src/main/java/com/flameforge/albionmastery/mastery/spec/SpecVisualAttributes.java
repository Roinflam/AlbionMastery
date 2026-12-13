package com.flameforge.albionmastery.mastery.spec;

import com.flameforge.albionmastery.AmMod;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

import java.util.List;
import java.util.function.Supplier;

// 特化改的是时长，但对应的画面在别人的客户端上按原速播（客户端只有自己的专精数据）；借原版「可同步属性会广播给看得见这个玩家的客户端」的车，比自己发包省事。
// 存的是播放倍速（1.25 = 快两成半）不是耗时倍率；弓弩那条拉弦的推进本身也按它走（见 UseItemSpeedMixin），两端读同一个数，画面和结算对得齐
public final class SpecVisualAttributes {

    public static final Entry DRAW_SPEED = new Entry("visual_draw_speed");

    public static final Entry MELEE_SPEED = new Entry("visual_melee_speed");

    public static final Entry RELOAD_SPEED = new Entry("visual_reload_speed");

    // 开始施法那一刻按当前法术算，不看主手
    public static final Entry CAST_SPEED = new Entry("visual_cast_speed");

    public static final List<Entry> ALL = List.of(DRAW_SPEED, MELEE_SPEED, RELOAD_SPEED, CAST_SPEED);

    private SpecVisualAttributes() {
    }

    public static double of(LivingEntity entity, Entry attribute) {
        if (!attribute.isBound()) {
            return 1.0D;
        }
        AttributeInstance instance = entity.getAttribute(attribute.get());
        if (instance == null) {
            return 1.0D;
        }
        double value = instance.getValue();
        return Double.isFinite(value) && value > 0.0D ? value : 1.0D;
    }

    // 对象在这里就建好，平台登记的就是这一个实例；实体身上的属性表按 Holder 查，
    // 所以 get() 返回的必须是平台登记时拿到的那一个（NeoForge 上是 DeferredHolder），不能自己再包一个。
    public static final class Entry implements Supplier<Holder<Attribute>> {

        private final String path;
        private final Attribute attribute;
        private volatile Holder<Attribute> holder;

        private Entry(String path) {
            this.path = path;
            this.attribute = speed(AmMod.MOD_ID + "." + path);
        }

        public String path() {
            return this.path;
        }

        public Attribute attribute() {
            return this.attribute;
        }

        public void bind(Holder<Attribute> registered) {
            this.holder = registered;
        }

        public boolean isBound() {
            Holder<Attribute> current = this.holder;
            return current != null && current.isBound();
        }

        @Override
        public Holder<Attribute> get() {
            Holder<Attribute> current = this.holder;
            if (current == null) {
                throw new IllegalStateException("Attribute not registered yet: " + this.path);
            }
            return current;
        }
    }

    // setSyncable(true) 是关键：只有可同步的属性才会随 ClientboundUpdateAttributesPacket 发给每个看得见这个玩家的客户端
    private static Attribute speed(String key) {
        return new RangedAttribute("attribute.name." + key, 1.0D, 0.05D, 20.0D).setSyncable(true);
    }
}
