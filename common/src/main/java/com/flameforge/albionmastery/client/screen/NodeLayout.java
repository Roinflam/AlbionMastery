package com.flameforge.albionmastery.client.screen;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.client.weapon.WeaponEntry;
import com.flameforge.albionmastery.client.weapon.WeaponSource;
import com.flameforge.albionmastery.client.weapon.WeaponTypeGroup;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// 同一层的节点共用一个圈（外圈、类型圈半径和武器节点大小全图统一），来源之间只分角度、不分半径：按各自武器数算半径的话，武器多的来源会被顶得很远、少的缩在里面
// 每个来源只占一片扇形且有角度上限：按武器数正比分整圈，大来源会拿到两百多度，分支从别的来源头顶横穿过去
// 排完外圈还空着一大段时放开上限重排（buildWide）；外圈角度逐个累加而不是各组按比例居中，否则两个小组挨着时边缘节点会粘在一起
// 扇形有下限，被下限撑开的扇形不摊开里面的武器，整体居中、多出来的角度留白
public final class NodeLayout {

    // 相邻层半径保持 1.3～1.6 倍的差距，太小（比如 30 比 22）画面里分不出层次
    // 三个圈到中心的距离按 1 : 2 : 3 排，图再大也是等距的三环

    private static final double INFO_RADIUS = 105.0D;

    private static final double SOURCE_RADIUS = 54.0D;

    private static final double TYPE_RADIUS = 36.0D;

    private static final double WEAPON_RADIUS_MAX = 22.0D;

    private static final double WEAPON_RADIUS_MIN = 9.0D;

    private static final double WEAPON_GAP_FACTOR = 1.35D;

    // 中心节点放大后，来源节点离得太近会显得挤，分支还没散开就贴上中心；留出空白才有「从中心长出去」的感觉
    // 图大时来源圈跟着武器圈往外走（sourceRingFor），这里只是下限
    private static final double SOURCE_RING_MIN = 430.0D;

    // 三圈到中心的距离按 1 : 2 : 3 排，三段一样长；来源圈写死的话，武器圈一大来源节点就全糊在中心，连线像伞骨
    private static final double SOURCE_RING_RATIO = 1.0D / 3.0D;

    // 按两圈之间的距离取比例，来源→类型和类型→武器两段永远一样长；按外圈半径的倍数算的话，武器越多两段差得越远
    private static final double TYPE_RING_RATIO = 0.5D;

    private static final double TYPE_RING_MIN = 780.0D;

    private static final double TYPE_RING_MARGIN = 260.0D;

    private static final double WEAPON_RING_MIN = 1240.0D;

    // 上千件武器时半径顶到上限就只能压缩节点和间距，挤成一堆小点；缩放范围跟着图走，宁可让图更大
    // 四万的半径下一圈能按满尺寸放下约四千件武器
    private static final double WEAPON_RING_MAX = 40000.0D;

    // 只有两三件武器的类型按实际数量分角度，类型节点（比武器节点大得多）会和隔壁挤在一起
    // 给个下限，里面的武器仍按正常间距居中排，多出来的角度留白
    private static final double MIN_TYPE_UNITS = 8.0D;

    // 只有一两把武器的小类型只按 MIN_TYPE_UNITS 兜底，和相邻类型的间隙仍偏小，所以多补一点（两把的补得少些）
    // 武器多的类型不受影响
    private static final double SINGLE_WEAPON_TYPE_EXTRA_UNITS = 2.8D;

    private static final double DOUBLE_WEAPON_TYPE_EXTRA_UNITS = 1.4D;

    private static final double MAX_SOURCE_WEDGE_DEG = 125.0D;

    // 到这个武器总数时三圈最小半径回到原值，更少就按平方根收小；只看武器总数，不看来源有几个
    private static final double RING_SCALE_REF_WEAPONS = 240.0D;

    // 再小来源圈就贴到中心节点上（中心 105 + 来源 54，收到六成是 258，中间只剩一百来格）
    // 正是 SOURCE_RING_MIN 说的「分支还没散开就贴上中心」
    private static final double RING_SCALE_FLOOR = 0.6D;

    // 取 MAX_SOURCE_GAP_DEG：老规则排满一圈时片间空隙最宽也就这么宽，外圈哪段空得比它还宽就是排剩下的
    // 常量声明在 MAX_SOURCE_GAP_DEG 前面，写全类名才能直接引用它
    private static final double WIDE_TRIGGER_EMPTY_DEG = NodeLayout.MAX_SOURCE_GAP_DEG;

    private static final double WIDE_SOURCE_WEDGE_DEG = 200.0D;

    // 会走到重排的图来源都不多，空隙给宽一点各家边界才分得清
    // 同时也是重排的门槛：老规则的扇形加上这么宽的空隙已经占满一圈，就没有拉开的余地
    private static final double WIDE_SOURCE_GAP_DEG = 16.0D;

    // 武器圈被最小半径兜住、排不满一圈时，统一角度单位最多拉开几倍去铺满；全图仍是同一个单位
    private static final double WIDE_STRETCH_MAX = 1.6D;

    // 只有一个大类型时铺满整圈，类型节点到对面武器的连线会穿过盘心（偏 180 度必穿心，偏 135 度离中心只剩类型圈半径的一半不到）
    // 超了就把角度单位压小，底下留一段空，由界面按内容取景兜底
    private static final double MAX_TYPE_SPAN_DEG = 200.0D;

    private static final double MIN_SOURCE_WEDGE_DEG = 26.0D;

    private static final double MAX_SOURCE_GAP_DEG = 46.0D;

    private static final double MIN_SOURCE_GAP_DEG = 10.0D;

    private static final double EQUAL_GAP_SHARE = 0.18D;

    private static final double EQUAL_GAP_MIN_DEG = 8.0D;

    private static final double EQUAL_GAP_MAX_DEG = 30.0D;

    private static final double GROUP_GAP_UNITS = 1.4D;

    private static final float DEPTH_DELAY_MS = 70.0F;

    private static final float INDEX_DELAY_MS = 6.0F;

    // 武器多时把逐件间隔摊薄，整轮出现动画都在这个时间内跑完
    // 固定错开的话五六百件武器最后一件要等三秒多，想看的那把排在后面就很难受
    private static final float TOTAL_STAGGER_MS = 620.0F;

    private NodeLayout() {
    }

    // 返回的是第一个武器中心到最后一个武器中心跨越的单位数，所以是数量减一再加上组间空隙，不是简单的数量求和
    private static double unitsOf(WeaponSource source) {
        double total = 0.0D;
        int groups = 0;
        for (WeaponTypeGroup group : source.types()) {
            if (group.weapons().isEmpty()) {
                continue;
            }
            total += allocationUnits(group);
            groups++;
        }
        return Math.max(1.0D, total - 1.0D + GROUP_GAP_UNITS * Math.max(0, groups - 1));
    }

    private static double allocationUnits(WeaponTypeGroup group) {
        int size = group.weapons().size();
        if (size <= 0) {
            return 0.0D;
        }
        double base = Math.max(size, MIN_TYPE_UNITS);
        if (size == 1) {
            return base + SINGLE_WEAPON_TYPE_EXTRA_UNITS;
        }
        if (size == 2) {
            return base + DOUBLE_WEAPON_TYPE_EXTRA_UNITS;
        }
        return base;
    }

    public static List<MasteryNode> build(List<WeaponSource> sources) {
        List<MasteryNode> nodes = new ArrayList<>();
        MasteryNode info = new MasteryNode(MasteryNode.Type.INFO, 0.0D, 0.0D, INFO_RADIUS,
                null, null, null, null, 0.0F);
        nodes.add(info);

        List<WeaponSource> active = new ArrayList<>();
        for (WeaponSource source : sources) {
            if (source.weaponCount() > 0) {
                active.add(source);
            }
        }
        if (active.isEmpty()) {
            return nodes;
        }

        int count = active.size();
        double[] units = new double[count];
        double totalUnits = 0.0D;
        double maxUnits = 1.0D;
        for (int i = 0; i < count; i++) {
            units[i] = Math.max(1.0D, unitsOf(active.get(i)));
            totalUnits += units[i];
            maxUnits = Math.max(maxUnits, units[i]);
        }

        int totalWeapons = 0;
        for (WeaponSource source : active) {
            totalWeapons += source.weaponCount();
        }
        float indexDelay = Math.min(INDEX_DELAY_MS, TOTAL_STAGGER_MS / Math.max(1, totalWeapons));

        double scale = ringScaleFor(totalWeapons);
        double desiredSpacing = WEAPON_RADIUS_MAX * 2.0D * WEAPON_GAP_FACTOR;

        if (count == 1) {
            return buildSingleSource(nodes, info, active.get(0), units[0], desiredSpacing, scale, indexDelay);
        }

        double maxWedge = Math.toRadians(MAX_SOURCE_WEDGE_DEG);
        double minWedge = Math.toRadians(MIN_SOURCE_WEDGE_DEG);
        double minGap = Math.toRadians(MIN_SOURCE_GAP_DEG);
        // 一圈有 count 个空隙（最后一片和第一片之间也有一个）
        int gapCount = count;

        double arcBudget = Math.max(Math.toRadians(30.0D), Math.PI * 2.0D - minGap * gapCount);

        // 半径取两个下限里大的：最大的一片按理想间距排开不超过单片上限；所有片加起来按理想间距排开后，总角度塞得进一圈（已扣掉最小空隙）
        double ring = Math.max(WEAPON_RING_MIN * scale,
                Math.max(maxUnits * desiredSpacing / maxWedge,
                        totalUnits * desiredSpacing / arcBudget));
        ring = Math.min(WEAPON_RING_MAX, ring);

        // 半径撞到上限还是塞不下（武器实在太多），就把间距连同节点一起等比缩小
        double spacing = Math.min(desiredSpacing,
                Math.min(maxWedge * ring / maxUnits, arcBudget * ring / totalUnits));
        double weaponRadius = Math.max(WEAPON_RADIUS_MIN,
                Math.min(WEAPON_RADIUS_MAX, spacing / (2.0D * WEAPON_GAP_FACTOR)));
        double typeRing = typeRingFor(ring, scale);
        double unitAngle = spacing / ring;

        double[] wedges = new double[count];
        double usedArc = 0.0D;
        if (MasteryConfig.CLIENT.equalSourceWedges.get()) {
            // 剑这种把全部模组的剑都收进来的来源武器特别多，按数量分会吃掉整圈大半、别的来源挤在一起；平分后各家边界清楚
            // 半径按最大的那片重新算，让它在等分的角度里尽量还能按理想间距排开
            double share = Math.PI * 2.0D / count;
            double equalGap = Math.max(Math.toRadians(EQUAL_GAP_MIN_DEG),
                    Math.min(Math.toRadians(EQUAL_GAP_MAX_DEG), share * EQUAL_GAP_SHARE));
            double equalWedge = share - equalGap;
            ring = Math.min(WEAPON_RING_MAX,
                    Math.max(WEAPON_RING_MIN * scale, maxUnits * desiredSpacing / equalWedge));
            spacing = Math.min(desiredSpacing, equalWedge * ring / maxUnits);
            weaponRadius = Math.max(WEAPON_RADIUS_MIN,
                    Math.min(WEAPON_RADIUS_MAX, spacing / (2.0D * WEAPON_GAP_FACTOR)));
            typeRing = typeRingFor(ring, scale);
            unitAngle = spacing / ring;
            for (int i = 0; i < count; i++) {
                wedges[i] = equalWedge;
            }
            usedArc = equalWedge * count + equalGap * (count - 1);
            return placeSources(nodes, active, info, wedges, equalGap, usedArc, units, unitAngle,
                    ring, weaponRadius, typeRing, sourceRingFor(ring, scale), indexDelay);
        }

        for (int i = 0; i < count; i++) {
            wedges[i] = Math.max(minWedge, Math.min(maxWedge, units[i] * unitAngle));
            usedArc += wedges[i];
        }

        // 下限撑开后总角度可能超过一圈（来源特别多、又都很小），等比压回去；片内的武器仍按 unitAngle 排，排不下才跟着缩（见 layoutTypes）
        // 空隙数是 count 而不是 count - 1：这是一圈，最后一片和第一片之间也隔着一个
        double arcLimit = Math.PI * 2.0D - minGap * count;
        if (usedArc > arcLimit) {
            double shrink = arcLimit / usedArc;
            for (int i = 0; i < count; i++) {
                wedges[i] *= shrink;
            }
            usedArc = arcLimit;
        }

        double gap = Math.min(Math.toRadians(MAX_SOURCE_GAP_DEG),
                Math.max(minGap, (Math.PI * 2.0D - usedArc) / count));
        // 摆放时只用到 count - 1 个空隙，第 count 个就是最后一片到第一片之间
        // 自然剩下的那段；空隙被上限压住时剩下的会更宽，落在正下方，不会更窄
        double wedgeSum = usedArc;
        usedArc += gap * (count - 1);

        placeSources(nodes, active, info, wedges, gap, usedArc, units, unitAngle,
                ring, weaponRadius, typeRing, sourceRingFor(ring, scale), indexDelay);

        double packedWidest = widestWeaponGap(nodes);
        if (wedgeSum + Math.toRadians(WIDE_SOURCE_GAP_DEG) * count >= Math.PI * 2.0D
                || packedWidest <= Math.toRadians(WIDE_TRIGGER_EMPTY_DEG)) {
            return nodes;
        }
        List<MasteryNode> packed = new ArrayList<>(nodes);
        nodes.subList(1, nodes.size()).clear();
        buildWide(nodes, info, active, units, maxUnits, unitAngle, desiredSpacing, scale, indexDelay);
        // 每个来源只有一两件武器的极小图，最宽的空档是类型自己的留白，单位拉大它跟着变宽，重排反而更空，这时用回老规则那版
        return widestWeaponGap(nodes) < packedWidest ? nodes : packed;
    }

    // 放开单片上限重排，武器圈收到刚好铺满一圈：半径取最小半径、最大片按理想间距不超上限、按理想间距铺满一圈三者里最大的
    // 武器圈被最小半径兜住仍排不满时，角度单位再拉开，最多 WIDE_STRETCH_MAX 倍，全图始终是同一个单位；片间空隙均分剩下的角度，超过 MAX_SOURCE_GAP_DEG 的部分落在正下方
    private static List<MasteryNode> buildWide(List<MasteryNode> nodes, MasteryNode info, List<WeaponSource> active,
                                               double[] units, double maxUnits, double packedUnit,
                                               double desiredSpacing, double scale, float indexDelay) {
        int count = active.size();
        double maxWedge = Math.toRadians(WIDE_SOURCE_WEDGE_DEG);
        double minWedge = Math.toRadians(MIN_SOURCE_WEDGE_DEG);
        double minGap = Math.toRadians(WIDE_SOURCE_GAP_DEG);
        double fillUnit = fillUnitAngle(units, packedUnit, minWedge, Math.PI * 2.0D - minGap * count);

        double ring = Math.max(WEAPON_RING_MIN * scale,
                Math.max(maxUnits * desiredSpacing / maxWedge, desiredSpacing / fillUnit));
        ring = Math.min(WEAPON_RING_MAX, ring);
        double spacing = Math.min(desiredSpacing, Math.min(maxWedge * ring / maxUnits, fillUnit * ring));
        double weaponRadius = Math.max(WEAPON_RADIUS_MIN,
                Math.min(WEAPON_RADIUS_MAX, spacing / (2.0D * WEAPON_GAP_FACTOR)));
        // 上面的半径已经保证 spacing / ring 不超过后两项，这里只会往大拉
        double unitAngle = Math.min(spacing / ring * WIDE_STRETCH_MAX, Math.min(maxWedge / maxUnits, fillUnit));

        double[] wedges = new double[count];
        double usedArc = 0.0D;
        for (int i = 0; i < count; i++) {
            wedges[i] = Math.max(minWedge, units[i] * unitAngle);
            usedArc += wedges[i];
        }
        double gap = Math.min(Math.toRadians(MAX_SOURCE_GAP_DEG),
                Math.max(minGap, (Math.PI * 2.0D - usedArc) / count));
        usedArc += gap * (count - 1);

        return placeSources(nodes, active, info, wedges, gap, usedArc, units, unitAngle,
                ring, weaponRadius, typeRingFor(ring, scale), sourceRingFor(ring, scale), indexDelay);
    }

    // 撑开的那几片不随单位变：先假设都不撑算出单位，再把会被撑开的挑出来、扣掉它们的定额重算，直到没有新的被撑开（最多来源数那么多轮）
    // 调用前已确认 packedUnit 下还排得进去，结果不会比它小
    private static double fillUnitAngle(double[] units, double packedUnit, double minWedge, double budget) {
        boolean[] padded = new boolean[units.length];
        double unit = packedUnit;
        for (int round = 0; round <= units.length; round++) {
            double free = budget;
            double freeUnits = 0.0D;
            for (int i = 0; i < units.length; i++) {
                if (padded[i]) {
                    free -= minWedge;
                } else {
                    freeUnits += units[i];
                }
            }
            if (freeUnits <= 0.0D) {
                break;
            }
            unit = free / freeUnits;
            boolean changed = false;
            for (int i = 0; i < units.length; i++) {
                if (!padded[i] && units[i] * unit < minWedge) {
                    padded[i] = true;
                    changed = true;
                }
            }
            if (!changed) {
                break;
            }
        }
        return Math.max(packedUnit, unit);
    }

    private static double widestWeaponGap(List<MasteryNode> nodes) {
        int count = 0;
        for (MasteryNode node : nodes) {
            if (node.type == MasteryNode.Type.WEAPON) {
                count++;
            }
        }
        if (count == 0) {
            return Math.PI * 2.0D;
        }
        double[] angles = new double[count];
        int i = 0;
        for (MasteryNode node : nodes) {
            if (node.type == MasteryNode.Type.WEAPON) {
                angles[i++] = Math.atan2(node.graphY, node.graphX);
            }
        }
        Arrays.sort(angles);
        double widest = angles[0] + Math.PI * 2.0D - angles[count - 1];
        for (int k = 1; k < count; k++) {
            widest = Math.max(widest, angles[k] - angles[k - 1]);
        }
        return widest;
    }

    // 武器很少时外圈被最小半径兜住，角度单位又按整圈均分，同一类型相邻武器的间距会拉到理想值的好几倍；不像 buildWide 限制倍数是有意的：单来源只在配置踢掉原版剑斧弓弩时才出现，不值得另加规则
    // 来源节点到对面类型的连线直着拉会横穿中心，界面按「沿来源圈走到类型的方位、再径直出去」画（MasteryScreen.isArcLink）
    private static List<MasteryNode> buildSingleSource(List<MasteryNode> nodes, MasteryNode info,
                                                       WeaponSource source, double units,
                                                       double desiredSpacing, double scale,
                                                       float indexDelay) {
        double slots = units + 1.0D + GROUP_GAP_UNITS;
        double unitAngle = Math.PI * 2.0D / slots;
        int maxWeapons = 1;
        for (WeaponTypeGroup group : source.types()) {
            maxWeapons = Math.max(maxWeapons, group.weapons().size());
        }
        double maxTypeSpan = Math.toRadians(MAX_TYPE_SPAN_DEG);
        if (maxWeapons > 1 && unitAngle * (maxWeapons - 1) > maxTypeSpan) {
            unitAngle = maxTypeSpan / (maxWeapons - 1);
        }
        double ring = Math.min(WEAPON_RING_MAX, Math.max(WEAPON_RING_MIN * scale, desiredSpacing / unitAngle));
        double weaponRadius = Math.max(WEAPON_RADIUS_MIN,
                Math.min(WEAPON_RADIUS_MAX, unitAngle * ring / (2.0D * WEAPON_GAP_FACTOR)));
        double sourceRing = sourceRingFor(ring, scale);
        double top = -Math.PI / 2.0D;

        MasteryNode sourceNode = new MasteryNode(
                MasteryNode.Type.SOURCE, 0.0D, -sourceRing,
                SOURCE_RADIUS, source, null, null, info, DEPTH_DELAY_MS);
        nodes.add(sourceNode);
        // 扇形从正下方起、转满一圈：内容在整圈里居中，正好以正上方为中心
        layoutTypes(nodes, source, sourceNode, top - Math.PI, Math.PI * 2.0D, units, unitAngle,
                ring, weaponRadius, typeRingFor(ring, scale), 0, indexDelay);
        return nodes;
    }

    // 界面算打开镜头时也用它分辨「三圈收小了的图」，见 MasteryScreen.fitZoom
    static double ringScaleFor(int totalWeapons) {
        double scale = Math.sqrt(totalWeapons / RING_SCALE_REF_WEAPONS);
        return Math.max(RING_SCALE_FLOOR, Math.min(1.0D, scale));
    }

    private static double sourceRingFor(double ring, double scale) {
        return Math.max(SOURCE_RING_MIN * scale, ring * SOURCE_RING_RATIO);
    }

    private static double typeRingFor(double ring, double scale) {
        double sourceRing = sourceRingFor(ring, scale);
        double middle = sourceRing + (ring - sourceRing) * TYPE_RING_RATIO;
        return Math.max(TYPE_RING_MIN * scale, Math.min(ring - TYPE_RING_MARGIN * scale, middle));
    }

    private static List<MasteryNode> placeSources(List<MasteryNode> nodes, List<WeaponSource> active,
                                                  MasteryNode info, double[] wedges, double gap,
                                                  double usedArc, double[] units, double unitAngle,
                                                  double ring, double weaponRadius, double typeRing,
                                                  double sourceRing, float indexDelay) {
        double cursor = -Math.PI / 2.0D - usedArc / 2.0D;
        int weaponIndex = 0;

        for (int s = 0; s < active.size(); s++) {
            WeaponSource source = active.get(s);
            double wedge = wedges[s];
            double center = cursor + wedge / 2.0D;

            MasteryNode sourceNode = new MasteryNode(
                    MasteryNode.Type.SOURCE,
                    Math.cos(center) * sourceRing, Math.sin(center) * sourceRing,
                    SOURCE_RADIUS, source, null, null, info,
                    DEPTH_DELAY_MS + s * 24.0F);
            nodes.add(sourceNode);

            weaponIndex = layoutTypes(nodes, source, sourceNode, cursor, wedge, units[s], unitAngle,
                    ring, weaponRadius, typeRing, weaponIndex, indexDelay);
            cursor += wedge + gap;
        }
        return nodes;
    }

    // 内容不一定占满整片扇形：扇形被下限撑开时，武器仍按全图统一的角度单位排，整体居中、两侧留白，小来源的疏密和大来源一致
    private static int layoutTypes(List<MasteryNode> out, WeaponSource source, MasteryNode sourceNode,
                                   double wedgeStart, double wedge, double units, double unitAngle,
                                   double radius, double weaponRadius, double typeRing,
                                   int weaponIndex, float indexDelay) {
        // 一件武器占的角度：正常用全图统一值；万一这一片被压窄了塞不下，退回按扇形均分
        double unit = Math.min(unitAngle, wedge / Math.max(1.0D, units));
        // 内容整体居中：units * unit 是首尾两个武器中心之间的跨度
        double cursor = wedgeStart + (wedge - units * unit) / 2.0D;

        // 只有一个类型也照样画类型节点：少画一层的话那一支的深度和别的来源不一样，摆在一张图上很别扭
        for (int t = 0; t < source.types().size(); t++) {
            WeaponTypeGroup group = source.types().get(t);
            List<WeaponEntry> weapons = group.weapons();
            if (weapons.isEmpty()) {
                continue;
            }
            double allocation = allocationUnits(group);
            double spanStart = cursor;
            double spanEnd = cursor + (allocation - 1) * unit;
            double typeCenter = (spanStart + spanEnd) / 2.0D;
            cursor = spanEnd + (GROUP_GAP_UNITS + 1.0D) * unit;

            MasteryNode parent = new MasteryNode(
                    MasteryNode.Type.TYPE,
                    Math.cos(typeCenter) * typeRing, Math.sin(typeCenter) * typeRing,
                    TYPE_RADIUS, source, group, null, sourceNode,
                    DEPTH_DELAY_MS * 2.0F + t * 18.0F);
            out.add(parent);

            double used = (weapons.size() - 1) * unit;
            double first = typeCenter - used / 2.0D;
            for (int i = 0; i < weapons.size(); i++) {
                double angle = first + unit * i;
                out.add(new MasteryNode(
                        MasteryNode.Type.WEAPON,
                        Math.cos(angle) * radius, Math.sin(angle) * radius,
                        weaponRadius, null, group, weapons.get(i), parent,
                        DEPTH_DELAY_MS * 3.0F + weaponIndex * indexDelay));
                weaponIndex++;
            }
        }
        return weaponIndex;
    }
}


