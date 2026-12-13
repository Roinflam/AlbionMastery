package com.flameforge.albionmastery.client;

import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

// TACZ 的动画推进只看真实时间、没有速度系数，所以按段补速。每段动画开播时定一次速：换弹时待机、行走、瞄准的轨道也在播，统一加速会把它们一起带快。
// 先按动画名归类，认不出再按触发输入（枪包改了动画名，输入还是那几个）；都认不出就 1.0 倍，宁可不改也别把循环动画加快。
public final class AnimationSpeeds {

    // 倍速上下限：再快要看得清，再慢不能像卡住
    private static final double MIN_SPEED = 0.25D;

    private static final double MAX_SPEED = 4.0D;

    // 按调用层次叠一摞：lua 脚本处理一个输入时会再 trigger 别的输入（比如瞄准时打断检视）。
    // 用 ThreadLocal 是因为开火的定时器线程也会调到状态机。
    private static final ThreadLocal<Deque<String>> INPUTS = ThreadLocal.withInitial(ArrayDeque::new);

    private AnimationSpeeds() {
    }

    public enum Kind {
        NONE,
        RELOAD,
        BOLT,
        DRAW,
        SHOOT,
        AIM,
        SPRINT,
        MELEE
    }

    public static void pushInput(@Nullable String input) {
        INPUTS.get().push(input == null ? "" : input);
    }

    public static void popInput() {
        Deque<String> stack = INPUTS.get();
        if (!stack.isEmpty()) {
            stack.pop();
        }
    }

    // 每帧推进状态机前调：那一刻不在任何输入的处理过程中，残留的只可能是上次处理中途出错漏掉的，不清会把后面的动画归错类。
    public static void clearInputs() {
        INPUTS.get().clear();
    }

    public static double speedForNewClip(@Nullable String clipName) {
        Kind kind = classify(clipName);
        return kind == Kind.NONE ? 1.0D : speedOf(kind);
    }

    private static Kind classify(@Nullable String clipName) {
        Kind byName = fromClipName(clipName == null ? "" : clipName.toLowerCase(Locale.ROOT));
        if (byName != null) {
            return byName;
        }
        Kind byInput = fromInput(INPUTS.get().peek());
        return byInput == null ? Kind.NONE : byInput;
    }

    @Nullable
    private static Kind fromClipName(String clip) {
        if (clip.isEmpty()) {
            return null;
        }
        // 空仓挂机待机、检视、收枪、切火力模式、转管枪的旋转、散热：都是循环或者没有对应特化的动作
        if (clip.startsWith("idle") || clip.startsWith("static") || clip.startsWith("walk")
                || clip.startsWith("inspect") || clip.startsWith("put_away") || clip.startsWith("fire_select")
                || clip.startsWith("spin") || clip.contains("heat") || clip.startsWith("jump")
                // 下面这些是状态机在别的输入处理过程中顺手起的（战术滑铲、趴下、开关机瞄），
                // 名字认不出来就会去问「当时是哪个输入」，答案是错的——它们和那个输入没关系
                || clip.startsWith("slide") || clip.startsWith("crawl") || clip.startsWith("sight")
                || clip.startsWith("put_down")) {
            return Kind.NONE;
        }
        // 冲刺的起手和收手跟着「冲刺后多久能开火」走，中间那段循环不动
        if (clip.equals("run_start") || clip.equals("run_end")) {
            return Kind.SPRINT;
        }
        if (clip.startsWith("run")) {
            return Kind.NONE;
        }
        if (clip.startsWith("reload")) {
            return Kind.RELOAD;
        }
        // bolt_caught 是空仓挂机的待机姿势，不是拉栓动作
        if (clip.startsWith("bolt_caught")) {
            return Kind.NONE;
        }
        if (clip.startsWith("bolt")) {
            return Kind.BOLT;
        }
        if (clip.startsWith("draw")) {
            return Kind.DRAW;
        }
        if (clip.startsWith("shoot")) {
            return Kind.SHOOT;
        }
        if (clip.startsWith("aim")) {
            return Kind.AIM;
        }
        // 枪自带的刺刀 / 枪托近战没有对应特化，别跟着刀包的攻速一起变
        if (clip.startsWith("melee_bayonet") || clip.equals("melee_stock") || clip.equals("melee_push")) {
            return Kind.NONE;
        }
        if (clip.startsWith("melee")) {
            return Kind.MELEE;
        }
        return null;
    }

    @Nullable
    private static Kind fromInput(@Nullable String input) {
        if (input == null || input.isEmpty()) {
            return null;
        }
        return switch (input) {
            case "reload" -> Kind.RELOAD;
            // "blot" 是 TACZ 自己拼错的拉栓输入，正式版本里就是这个词；"bolt" 一起认着，以防哪天改回来
            case "blot", "bolt", "bolt_normal" -> Kind.BOLT;
            case "draw" -> Kind.DRAW;
            case "shoot" -> Kind.SHOOT;
            case "aim", "aim_retreat" -> Kind.AIM;
            case "attack_left", "attack_right" -> Kind.MELEE;
            default -> null;
        };
    }

    // 按本地玩家主手武器的特化算：第一人称动画只为自己的手持物品播。
    // 旁观别人时相机实体不是自己，一律 1.0，别拿自己的特化去改别人的枪。
    private static double speedOf(Kind kind) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.getCameraEntity() != player) {
            return 1.0D;
        }
        SpecializationValues values = SpecializationEffects.forStack(player, player.getMainHandItem());
        double speed = switch (kind) {
            case RELOAD -> inverse(values.reloadTime());
            case BOLT -> inverse(values.boltTime());
            case DRAW -> inverse(values.drawTime());
            // 射速本来就是「倍速」的语义：1.3 倍射速，枪跳动画也放快到 1.3 倍
            case SHOOT -> positive(values.fireRate());
            case AIM -> inverse(values.adsTime());
            case SPRINT -> inverse(values.sprintTime());
            case MELEE -> inverse(values.attackInterval());
            default -> 1.0D;
        };
        return speed == 1.0D ? 1.0D : Mth.clamp(speed, MIN_SPEED, MAX_SPEED);
    }

    private static double inverse(double timeFactor) {
        return timeFactor > 0.0D && Double.isFinite(timeFactor) ? 1.0D / timeFactor : 1.0D;
    }

    private static double positive(double value) {
        return value > 0.0D && Double.isFinite(value) ? value : 1.0D;
    }

    // 不是线程安全的，也不需要：动画只在渲染线程上推进。
    public static final class VirtualClock {

        private long lastReal;

        private long lastVirtual;

        private boolean fresh = true;

        public long advance(long realNanos, double scale) {
            if (this.fresh) {
                // 第一次直接对齐真实时间，让还没开始播的动画和别的 Runner 的时间对得上
                this.fresh = false;
                this.lastReal = realNanos;
                this.lastVirtual = realNanos;
                return realNanos;
            }
            long delta = realNanos - this.lastReal;
            this.lastReal = realNanos;
            if (delta > 0L) {
                this.lastVirtual += scale == 1.0D ? delta : (long) (delta * scale);
            }
            return this.lastVirtual;
        }
    }
}
