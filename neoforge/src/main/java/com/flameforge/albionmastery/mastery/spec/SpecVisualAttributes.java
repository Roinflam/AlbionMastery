package com.flameforge.albionmastery.mastery.spec;

import com.flameforge.albionmastery.AlbionMastery;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

import java.util.List;
import java.util.function.Supplier;

/**
 * 「这个玩家的动作该放多快」——做成几个会自动同步的玩家属性。
 *
 * <p>补的是什么：特化改的是时长（换弹耗时、拉弓速度、出手间隔），可这些时长对应的画面
 * 在别人的客户端上一概按原速播——客户端只有自己的专精数据，查不到别人的特化。
 * 原版的属性系统本来就会把「可同步」的属性广播给所有看得见这个玩家的客户端，
 * 借它的车比自己发包省事得多：服务端在 {@link SpecMoveSpeed#refresh} 里挂上修饰符，
 * 所有人的客户端立刻就知道该以几倍速播他的动作。
 *
 * <p>这几个属性存的都是<b>播放倍速</b>（1.25 = 快两成半），不是耗时倍率，
 * 用的时候直接乘进动画速度即可，不用再各自换算一次。
 *
 * <p>弓弩那条还有第二个用处：拉弦的推进本身就按这个属性走（见 {@code UseItemSpeedMixin}），
 * 两端读的是同一个数，所以画面和结算天然对齐，不会出现「画面拉满了其实没蓄满」。
 */
public final class SpecVisualAttributes {

    /** 拉弓 / 上弦的倍速（弓弩）。 */
    public static final Entry DRAW_SPEED = new Entry("visual_draw_speed");

    /** 近战出手的倍速（近战附属）。 */
    public static final Entry MELEE_SPEED = new Entry("visual_melee_speed");

    /** 换弹的倍速（枪械）。 */
    public static final Entry RELOAD_SPEED = new Entry("visual_reload_speed");

    /** 施法前摇的倍速（铁魔法）。这条是开始施法的那一刻按当前法术算的，不看主手。 */
    public static final Entry CAST_SPEED = new Entry("visual_cast_speed");

    /** 注册顺序就是这个顺序，平台各自把它们登记进属性注册表、加到玩家身上。 */
    public static final List<Entry> ALL = List.of(DRAW_SPEED, MELEE_SPEED, RELOAD_SPEED, CAST_SPEED);

    private SpecVisualAttributes() {
    }

    /**
     * 读某个实体身上的倍速。
     *
     * @param entity    实体
     * @param attribute 属性
     * @return 倍速；没有这个属性、或者值不合理时返回 1.0
     */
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

    /**
     * 一个倍速属性：注册名（命名空间是本模组）、属性对象，以及平台登记后拿到的 {@link Holder}。
     *
     * <p>对象在这里就建好，平台登记的就是这一个实例。实体身上的属性表按 Holder 查，
     * 所以 {@link #get()} 返回的必须是平台登记时拿到的那一个（NeoForge 上是 {@code DeferredHolder}），
     * 不能自己再包一个。
     */
    public static final class Entry implements Supplier<Holder<Attribute>> {

        private final String path;
        private final Attribute attribute;
        private volatile Holder<Attribute> holder;

        private Entry(String path) {
            this.path = path;
            this.attribute = speed(AlbionMastery.MOD_ID + "." + path);
        }

        public String path() {
            return this.path;
        }

        public Attribute attribute() {
            return this.attribute;
        }

        /** 平台登记属性时调一次。 */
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

    /**
     * 一个取值范围合理的倍速属性。
     *
     * <p>{@code setSyncable(true)} 是关键：只有可同步的属性才会随
     * {@code ClientboundUpdateAttributesPacket} 发给每个看得见这个玩家的客户端。
     *
     * @param key 翻译键
     * @return 属性
     */
    private static Attribute speed(String key) {
        return new RangedAttribute("attribute.name." + key, 1.0D, 0.05D, 20.0D).setSyncable(true);
    }
}
