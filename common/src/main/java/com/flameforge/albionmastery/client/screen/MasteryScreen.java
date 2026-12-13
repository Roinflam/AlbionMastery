package com.flameforge.albionmastery.client.screen;

import com.flameforge.albionmastery.client.ClientMasteryCache;
import com.flameforge.albionmastery.client.KeyBindings;
import com.flameforge.albionmastery.client.rank.ClientRank;
import com.flameforge.albionmastery.client.rank.RankEmblem;
import com.flameforge.albionmastery.client.weapon.ClientWeaponRegistry;
import com.flameforge.albionmastery.client.weapon.WeaponEntry;
import com.flameforge.albionmastery.client.weapon.WeaponSource;
import com.flameforge.albionmastery.client.weapon.WeaponTypeGroup;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecRules;
import com.flameforge.albionmastery.mastery.spec.SpecPoints;
import com.flameforge.albionmastery.mastery.LevelCurve;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.rank.MasteryRank;
import com.flameforge.albionmastery.mastery.spec.SpecTerms;
import com.flameforge.albionmastery.mastery.spec.Specialization;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.network.C2SAdminActionPacket;
import com.flameforge.albionmastery.network.C2SSelectSpecializationPacket;
import com.flameforge.albionmastery.network.NetworkHandler;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.server.IntegratedServer;

// 也用来看别人的罗盘（排行榜点进来）：数据读取都走 data 字段，不直接读客户端缓存，只读模式靠这个
public class MasteryScreen extends Screen {

    private static final int PANEL_WIDTH = 186;

    private static final int PANEL_PAD = 10;

    private static final int LINE = 10;

    // 只兜底；真正的下限是 minZoom() 按图算的：写死一个值，武器少时能缩到看不见，几千把时又缩不到全貌
    private static final double MIN_ZOOM_FLOOR = 0.003D;

    // 上限也跟着图走：武器多的图节点本身小，要放得更大才看得清；武器少的图放同样倍数会变成满屏一个六边形
    private static final double MAX_NODE_PIXELS_AT_MAX_ZOOM = 80.0D;

    private static final double MAX_ZOOM_LOW = 3.0D;
    private static final double MAX_ZOOM_HIGH = 9.0D;

    private static final double MIN_ZOOM_WHOLE_FACTOR = 0.98D;

    // 每格倍数按当前图的缩放范围算，不写死；12 格是从全貌走到贴脸的总数
    private static final double ZOOM_NOTCHES = 12.0D;

    private static final double ZOOM_STEP_MIN = 1.15D;
    private static final double ZOOM_STEP_MAX = 2.0D;

    // 全貌下中心 / 来源 / 类型按真实比例只剩一个点，给屏幕半径下限当认路用，都比真实半径小所以放大后不会跳
    // 实际用的值还要按圈间距再压一道，见 updateRadiusFloors()
    private static final double INFO_MIN_SCREEN_RADIUS = 18.0D;
    private static final double SOURCE_MIN_SCREEN_RADIUS = 13.0D;
    private static final double TYPE_MIN_SCREEN_RADIUS = 8.0D;

    // 下限最多占相邻两圈间距的比例：中心 0.38 + 来源 0.28 = 0.66，留三成多空着让连线看得见
    // 类型之间横向挤不管，纵向盖住别的圈才要紧
    private static final double INFO_FLOOR_SHARE = 0.38D;
    private static final double SOURCE_FLOOR_SHARE = 0.28D;
    private static final double TYPE_FLOOR_SHARE = 0.28D;

    private double infoFloor;
    private double sourceFloor;
    private double typeFloor;

    private static final float LABEL_SCALE_MIN = 0.5F;
    private static final float LABEL_SCALE_MAX = 1.1F;

    private static final float ICON_MIN_SCREEN_RADIUS = 1.5F;

    // 全貌下图标缩一点，免得内圈和中心抢视觉重心，但又不能缩成空壳
    private static final float SOURCE_ICON_MIN_SCALE = 0.68F;

    // 类型节点比来源多，远景容易挤成一圈大图标，所以比来源再收一点
    private static final float TYPE_ICON_MIN_SCALE = 0.62F;

    // 物品图标是节点半径的 0.95 倍；法术贴图裁成六边形后正好是节点的形状，取 0.9 留一圈金边不顶到描边
    private static final float TEXTURE_ICON_RADIUS_FACTOR = 0.9F;

    private static final float TEXTURE_ICON_CROP = 0.97F;

    private static final float TINY_NODE_RADIUS = 3.0F;

    // 铭牌文字的缩放有下限，节点缩到两三个像素时铭牌反而比节点大，几千个节点就是几千次文字渲染
    // 缩到最小掉帧的大头在这里，不在六边形上
    private static final float LABEL_MIN_SCREEN_RADIUS = 5.0F;

    private static final int TYPE_LABEL_MIN_BUDGET = 30;

    // TACZ 枪械是自定义 3D 渲染，一个图标一次模型绘制，全貌下上百个全画会掉帧
    // 超过就取离视野中心近的前 N 个，正在看的那片一定有图标
    private static final int MAX_ICONS_PER_FRAME = 120;

    private static final double LEVEL_DETAIL_ZOOM = 0.55D;

    private static final double NAME_ZOOM = 0.68D;

    private static final float SUM_LABEL_SCALE = 0.82F;

    // 按像素不按倍数：武器多的图节点本身只有十来个单位大，同样倍数下只有几个像素，认不出图标
    private static final double FOCUS_NODE_PIXELS = 17.0D;

    private static final double FLY_FIT_FACTOR = 0.82D;

    // 几十件武器整排塞进屏幕每件只剩两三个像素，宁可先看清中间一段，两边拖一下就到
    private static final double FLY_TYPE_NODE_PIXELS = 7.0D;

    private static final long DOUBLE_CLICK_MS = 380L;

    private static final int TOOLTIP_PAD_X = 5;

    private static final int TOOLTIP_PAD_Y = 4;

    private static final int BAR_HEIGHT = 3;

    private static final int FLOW_DOTS = 3;

    private static final int CENTER_ARCS = 5;

    private static final double CENTER_RING_SHARE = 0.42D;

    private static final int MAXED_STARS = 4;

    private static final int ORBIT_DOTS = 6;

    // 放在字段上、不随 init 重建，改档重新 init 后卡片才不会被收掉
    private final ScaleKnob scaleKnob = new ScaleKnob(() -> init(Minecraft.getInstance(), this.width, this.height));

    private static final int HEADER_HEIGHT = 20;

    private static final int SEARCH_WIDTH = 150;

    private static final int SEARCH_PADDING = 5;

    private static final int SPEC_BULLET_WIDTH = 8;

    private static final double MIN_DEFAULT_NODE_PIXELS = 5.0D;

    // 三个像素还看得出是一圈图标、数得清件数，再小只剩一圈点，这时还是先保证看清
    // 只对武器不到 240 件的图生效
    private static final double FIT_NODE_PIXELS = 3.0D;

    // 再小就糊成一圈彩点：只装 TACZ 在 480×270 下约 1.9，TACZ 加拔刀剑在 640×360 下约 1.7（一个类型 60 把挤成一条扇面）
    // 打开先看清更有用，想看全貌自己往外滚
    private static final double FIT_TYPE_RING_PIXELS = 1.8D;

    // 排满一圈的图空隙最宽 46 度，加上小来源扇形的留白一般在五十度上下；取 60 度只放过真正空着一段的图
    private static final double FRAME_EMPTY_ARC_DEG = 60.0D;

    // 空档不一定在内容边上，裁不掉什么的图取景只会让盘心偏离屏幕中心，像镜头歪了
    // 能放大一成以上才说明空的那段确实在一边
    private static final double FRAME_MIN_GAIN = 1.10D;

    private static final int BUTTON_WIDTH = 74;
    private static final int BUTTON_HEIGHT = 17;

    private static final int BUTTON_GAP = 6;

    private static final int RANK_BADGE_WIDTH = 112;
    private static final int RANK_BADGE_HEIGHT = 28;

    // 徽记贴图 48 像素，GUI 缩放 2 时正好一比一
    private static final int RANK_EMBLEM_SIZE = 24;

    private static final float APPEAR_MS = 240.0F;

    private static final double PANEL_SCROLL_STEP = 18.0D;

    private List<WeaponSource> sources = List.of();
    private List<MasteryNode> nodes = List.of();

    @Nullable
    private MasteryNode selected;

    @Nullable
    private MasteryNode hovered;

    private final Set<MasteryNode> pathNodes = new HashSet<>();

    private int panelBottom = 120;

    private double panelScroll;

    // 直接量现成节点到中心的距离，不另算一遍布局，布局怎么改这里都跟着对
    private final double[] ringRadii = new double[MasteryNode.Type.values().length];

    // 没有来源时保持 0，装饰环不画，总比按凭空的默认值画出来对不上强
    private double sourceRingRadius;

    private int sourceCount;

    private int typeCount;

    // 中圈名字按整圈统一决定显示与否、截多长，以最挤的那一对为准；各看各的邻居会导致同一圈上有的有名字有的没有
    private double minTypeSpacing = Double.POSITIVE_INFINITY;

    @Nullable
    private MasteryNode panelNode;

    private boolean panelScrollable;

    @Nullable
    private EditBox searchBox;


    private final Set<MasteryNode> searchHits = new HashSet<>();

    private int mouseXNow;

    private int mouseYNow;

    // 存内容坐标（没减滚动量的 Y），点击时鼠标 Y 加上滚动量再比，免得面板一滚点击区就错位
    @Nullable
    private SpecButton specButton;

    private final List<AdminButton> adminButtons = new ArrayList<>();

    private final List<InfoTabHit> infoTabHits = new ArrayList<>();

    private static InfoTab infoTab = InfoTab.PROGRESS;

    @Nullable
    private String armedAdmin;
    private long armedUntilMs;

    private int panelViewTop;
    private int panelViewBottom;

    @Nullable
    private Progress frameProgress;

    // 来源节点要把底下上百件武器的等级加一遍，一帧里同一个节点只算一次，否则每帧要遍历好几轮武器表
    private final Map<String, Aggregate> frameAggregates = new HashMap<>();

    private long layoutTimeMs;
    private long lastFrameMs;

    private int frameStamp;

    private int rankStamp = -1;
    private long rankXpCache;

    private double panX;
    private double panY;
    private double zoom = 0.3D;
    private double targetZoom = 0.3D;

    private double outerRadius = 1.0D;

    private double focusRadius = 1.0D;

    private double weaponNodeRadius = 22.0D;

    private double ringScale = 1.0D;

    private double centerRingRadius;

    private boolean flying;

    private double flyCenterX;
    private double flyCenterY;

    // 只看图本身不看来源数：只剩拔刀剑一个来源时，布局为了不让连线穿过盘心只摊开两百度，底下空一段
    // 真正用不用还要看裁掉后放大得够不够，见 useFramedView()，和窗口比例有关所以用时再算
    private boolean contentFramed;

    private double contentMinX;
    private double contentMinY;
    private double contentMaxX;
    private double contentMaxY;

    @Nullable
    private MasteryNode lastClickedNode;
    private long lastClickMs;

    private boolean dragging;
    private double lastMouseX;
    private double lastMouseY;
    private boolean initialized;

    // 静态：界面每次打开都是新对象；只在本次游戏进程内有效
    @Nullable
    private static ViewState savedView;

    // 自己的界面是 ClientMasteryCache.data() 那个对象，同步包直接改它，界面跟着变；看别人时是从服务端拿来的独立副本
    private final MasteryData data;

    @Nullable
    private final Screen parentScreen;

    private final boolean viewOnly;

    // 点段位牌进段位之路时要带过去
    @Nullable
    private final Component owner;

    private boolean hasZoomAnchor;

    private double anchorGraphX;

    private double anchorGraphY;

    private double anchorScreenX;

    private double anchorScreenY;

    public MasteryScreen() {
        this(ClientMasteryCache.data(), null, null);
    }

    public MasteryScreen(MasteryData data, @Nullable Component owner, @Nullable Screen parent) {
        super(owner == null
                ? Component.translatable("gui.albionmastery.title")
                : Component.translatable("gui.albionmastery.title_viewing", owner));
        this.data = data;
        this.parentScreen = parent;
        this.viewOnly = owner != null;
        this.owner = owner;
    }

    @Override
    protected void init() {
        // 宽高按换完档的重算，窗口改大小、改档也走这里
        int[] scaled = ScreenScale.apply(this.minecraft);
        this.width = scaled[0];
        this.height = scaled[1];
        if (!this.initialized) {
            // 清单只在标记过期时重建（换存档、收到全量同步、标签重载），不然一两万件物品重扫一遍，开界面会明显卡一下
            this.sources = ClientWeaponRegistry.builtSources();
            rebuildNodes();
        } else {
            // 从特化页、排行榜回来或改窗口大小时不重建节点：选中链路还指着旧对象，整张图会按不在链路上压暗，上千把枪重造图标拖窗口也卡
            // 节点坐标是图空间的，和窗口大小无关，不用重算
            this.layoutTimeMs = Util.getMillis() - 600000L;
        }
        if (!this.initialized) {
            // 看别人的罗盘：手上的武器和记住的视角是自己的事，直接居中看全貌
            // 顺序不能换：对着物品按 B 就是要看这把，拿上次的视角顶掉等于废了这个功能
            if (this.viewOnly || (!focusHeldWeapon() && !restoreSavedView())) {
                if (useFramedView()) {
                    applyFramedView(false);
                } else {
                    this.zoom = fitZoom();
                    this.targetZoom = this.zoom;
                }
            }
            this.initialized = true;
        }
        // 搜索框用原版 EditBox：输入法、光标、选中、粘贴自己实现一遍不现实
        // 去掉边框后要自己留左右内边距，不然文字贴着描边
        String previousSearch = this.searchBox == null ? "" : this.searchBox.getValue();
        // 无边框的 EditBox 文字就画在 y 上，放 6 和标题、命中数同一条线
        // 右边留出命中数的位置，搜索词很长时不会叠在一起
        this.searchBox = new EditBox(this.font, this.width - SEARCH_WIDTH - 8 + SEARCH_PADDING, 6,
                SEARCH_WIDTH - SEARCH_PADDING * 2 - this.font.width("0000") - 4, HEADER_HEIGHT - 10,
                Component.translatable("gui.albionmastery.search"));
        this.searchBox.setHint(Component.translatable("gui.albionmastery.search")
                .withStyle(ChatFormatting.DARK_GRAY));
        this.searchBox.setBordered(false);
        this.searchBox.setTextColor(MasteryPalette.TEXT & 0xFFFFFF);
        this.searchBox.setTextColorUneditable(MasteryPalette.TEXT_DIM & 0xFFFFFF);
        this.searchBox.setMaxLength(48);
        this.searchBox.setValue(previousSearch);
        this.searchBox.setResponder(text -> updateSearch());
        // 只注册成可交互子组件、不注册成自动绘制：render 里已在 z=600 手动画了一次，
        // super.render 再在 z=0 画一次，选中文字的反色高亮会叠两层互相抵消
        addWidget(this.searchBox);
        updateSearch();

        this.lastFrameMs = Util.getMillis();
    }

    private void drawSearchFrame(GuiGraphics guiGraphics, long now) {
        int left = this.width - SEARCH_WIDTH - 8;
        int right = this.width - 8;
        int top = 3;
        int bottom = HEADER_HEIGHT - 3;

        boolean focused = this.searchBox != null && this.searchBox.isFocused();
        float pulse = focused ? 0.65F + 0.35F * (float) Math.sin(now / 320.0D) : 0.0F;
        int border = focused
                ? RenderUtil.withAlpha(MasteryPalette.GOLD_BRIGHT, 0.55F + 0.45F * pulse)
                : MasteryPalette.GOLD_DARK;

        guiGraphics.fill(left, top, right, bottom, 0xC0100C07);
        guiGraphics.fill(left, top, right, top + 1, border);
        guiGraphics.fill(left, bottom - 1, right, bottom, border);
        guiGraphics.fill(left, top, left + 1, bottom, border);
        guiGraphics.fill(right - 1, top, right, bottom, border);

        if (!this.searchHits.isEmpty()) {
            String count = String.valueOf(this.searchHits.size());
            int width = this.font.width(count);
            guiGraphics.drawString(this.font, count, right - width - SEARCH_PADDING,
                    top + (bottom - top - this.font.lineHeight) / 2 + 1,
                    MasteryPalette.GOLD, false);
        }

        // 不写的话没人知道回车能跳过去
        if (hasSearchHint()) {
            Component hint = this.searchHits.isEmpty()
                    ? Component.translatable("gui.albionmastery.search_empty")
                    : Component.translatable("gui.albionmastery.search_hint");
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(right, HEADER_HEIGHT + 4.0F, 0.0F);
            guiGraphics.pose().scale(0.75F, 0.75F, 1.0F);
            guiGraphics.drawString(this.font, hint, -this.font.width(hint), 0,
                    this.searchHits.isEmpty() ? MasteryPalette.WARN : MasteryPalette.TEXT_DIM, false);
            guiGraphics.pose().popPose();
        }
    }

    private boolean hasSearchHint() {
        return this.searchBox != null && !this.searchBox.getValue().trim().isEmpty();
    }

    private void updateSearch() {
        this.searchHits.clear();
        if (this.searchBox == null) {
            return;
        }
        String query = this.searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            return;
        }
        for (MasteryNode node : this.nodes) {
            Component name = node.displayName();
            if (name != null && name.getString().toLowerCase(Locale.ROOT).contains(query)) {
                this.searchHits.add(node);
            }
        }
    }

    private boolean jumpToFirstHit() {
        for (MasteryNode node : this.nodes) {
            if (!this.searchHits.contains(node)) {
                continue;
            }
            this.selected = node;
            updatePath();
            this.zoom = focusZoom();
            this.targetZoom = this.zoom;
            this.hasZoomAnchor = false;
            this.panX = -node.graphX * this.zoom;
            this.panY = -node.graphY * this.zoom;
            return true;
        }
        return false;
    }

    private void drawSearchHighlights(GuiGraphics guiGraphics, long now) {
        if (this.searchHits.isEmpty()) {
            return;
        }
        float pulse = 0.55F + 0.45F * (float) Math.sin(now / 260.0D);
        int color = RenderUtil.withAlpha(MasteryPalette.GOLD_BRIGHT, 0.35F + 0.45F * pulse);
        for (MasteryNode node : this.searchHits) {
            double screenX = baseX() + this.panX + node.graphX * this.zoom;
            double screenY = baseY() + this.panY + node.graphY * this.zoom;
            double radius = screenRadius(node) + 4.0D;
            if (screenX + radius < 0 || screenX - radius > this.width
                    || screenY + radius < 0 || screenY - radius > this.height) {
                continue;
            }
            // 四条边框拼方框比画圆便宜，缩得很小也看得见
            int left = (int) Math.round(screenX - radius);
            int right = (int) Math.round(screenX + radius);
            int top = (int) Math.round(screenY - radius);
            int bottom = (int) Math.round(screenY + radius);
            guiGraphics.fill(left, top, right, top + 1, color);
            guiGraphics.fill(left, bottom - 1, right, bottom, color);
            guiGraphics.fill(left, top, left + 1, bottom, color);
            guiGraphics.fill(right - 1, top, right, bottom, color);
        }
    }

    @Override
    public void removed() {
        super.removed();
        // 换回原版那一档；接着开别的专精界面时它的 init 会再换过去，中间不出帧
        ScreenScale.restore(Minecraft.getInstance());
        // 看别人的视角不记，不然回到自己的界面会对着别人那张图的坐标
        if (this.viewOnly) {
            return;
        }
        savedView = new ViewState(this.zoom, this.panX, this.panY,
                this.selected == null ? null : this.selected.dataKey());
    }

    @Override
    public void onClose() {
        if (this.parentScreen != null) {
            Minecraft.getInstance().setScreen(this.parentScreen);
        } else {
            super.onClose();
        }
    }

    // 断线或换服务器时调用：武器清单不同，拿旧坐标恢复会对着一片空白
    public static void forgetView() {
        savedView = null;
    }

    private double focusZoom() {
        return Mth.clamp(FOCUS_NODE_PIXELS / Math.max(1.0D, this.weaponNodeRadius), minZoom(), maxZoom());
    }

    // 跟着窗口和 GUI 缩放走，往外滚到底总能看到全貌
    // 不在全貌上再往里抬几格：每格倍数按范围算，图大窗口小时叠起来能到四五倍，缩到底连半张图都看不到
    private double minZoom() {
        double whole = Math.min(this.width, this.height) * 0.44D / Math.max(1.0D, this.outerRadius);
        // 下限不能高过上限的一半，否则滚轮只剩一两格可滚
        return Mth.clamp(whole * MIN_ZOOM_WHOLE_FACTOR, MIN_ZOOM_FLOOR, maxZoom() * 0.5D);
    }

    private double maxZoom() {
        return Mth.clamp(MAX_NODE_PIXELS_AT_MAX_ZOOM / Math.max(1.0D, this.weaponNodeRadius),
                MAX_ZOOM_LOW, MAX_ZOOM_HIGH);
    }

    private double zoomStep() {
        double range = maxZoom() / minZoom();
        return Mth.clamp(Math.pow(range, 1.0D / ZOOM_NOTCHES), ZOOM_STEP_MIN, ZOOM_STEP_MAX);
    }

    // 节点可能因为重载枪包变了，选中项按数据键重新找，找不到就只恢复镜头位置
    private boolean restoreSavedView() {
        ViewState view = savedView;
        if (view == null) {
            return false;
        }
        this.zoom = Mth.clamp(view.zoom(), minZoom(), maxZoom());
        this.targetZoom = this.zoom;
        this.panX = view.panX();
        this.panY = view.panY();
        if (view.selectedKey() != null) {
            for (MasteryNode node : this.nodes) {
                if (view.selectedKey().equals(node.dataKey())) {
                    this.selected = node;
                    updatePath();
                    break;
                }
            }
        }
        return true;
    }

    private boolean focusHeldWeapon() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ResolvedWeapon weapon = WeaponResolver.resolve(player.getItemInHand(hand),
                    ClientMasteryCache.snapshot().splitMeleeByPack);
            if (weapon == null) {
                continue;
            }
            for (MasteryNode node : this.nodes) {
                if (node.type == MasteryNode.Type.WEAPON && node.weapon != null
                        && node.weapon.key().equals(weapon.weaponKey())) {
                    this.selected = node;
                    updatePath();
                    // 不写死 0.75：统一外圈半径后整张图大了很多，0.75 等于贴着一个节点看，每次打开都得先往外滚半天
                    this.zoom = focusZoom();
                    this.targetZoom = this.zoom;
                    this.panX = -node.graphX * this.zoom;
                    this.panY = -node.graphY * this.zoom;
                    return true;
                }
            }
        }
        return false;
    }

    private int buttonX() {
        return 12;
    }

    private int buttonY() {
        return this.height - BUTTON_HEIGHT - 12;
    }

    private int scaleKnobX() {
        return (hasSecondButton() ? secondButtonX() : buttonX()) + BUTTON_WIDTH + BUTTON_GAP;
    }

    private boolean isOnButton(double mouseX, double mouseY) {
        return mouseX >= buttonX() && mouseX <= buttonX() + BUTTON_WIDTH
                && mouseY >= buttonY() && mouseY <= buttonY() + BUTTON_HEIGHT;
    }

    private void drawResetButton(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        drawFramedButton(guiGraphics, buttonX(), buttonY(),
                Component.translatable("gui.albionmastery.reset_view"), isOnButton(mouseX, mouseY));
    }

    private void drawFramedButton(GuiGraphics guiGraphics, int x, int y, Component label, boolean hover) {
        // 不透明：底下飘过的连线会从半透明的底色里透出来
        guiGraphics.fill(x, y, x + BUTTON_WIDTH, y + BUTTON_HEIGHT, hover ? MasteryPalette.PANEL_HOVER : MasteryPalette.PANEL);
        int border = hover ? MasteryPalette.GOLD : MasteryPalette.GOLD_DARK;
        guiGraphics.fill(x, y, x + BUTTON_WIDTH, y + 1, border);
        guiGraphics.fill(x, y + BUTTON_HEIGHT - 1, x + BUTTON_WIDTH, y + BUTTON_HEIGHT, border);
        guiGraphics.fill(x, y, x + 1, y + BUTTON_HEIGHT, border);
        guiGraphics.fill(x + BUTTON_WIDTH - 1, y, x + BUTTON_WIDTH, y + BUTTON_HEIGHT, border);
        guiGraphics.drawCenteredString(this.font, label,
                x + BUTTON_WIDTH / 2, y + (BUTTON_HEIGHT - 8) / 2 + 1,
                hover ? MasteryPalette.GOLD_BRIGHT : MasteryPalette.TEXT);
    }

    // 单人世界没开局域网时不画：榜上只有自己一行，点进去什么也看不到
    private boolean hasSecondButton() {
        if (this.viewOnly) {
            return true;
        }
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        return server == null || server.isPublished();
    }

    private int secondButtonX() {
        return buttonX() + BUTTON_WIDTH + BUTTON_GAP;
    }

    private boolean isOnSecondButton(double mouseX, double mouseY) {
        return hasSecondButton()
                && mouseX >= secondButtonX() && mouseX <= secondButtonX() + BUTTON_WIDTH
                && mouseY >= buttonY() && mouseY <= buttonY() + BUTTON_HEIGHT;
    }

    private void drawSecondButton(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (!hasSecondButton()) {
            return;
        }
        Component label = Component.translatable(this.viewOnly
                ? "gui.albionmastery.leaderboard.back"
                : "gui.albionmastery.leaderboard.open");
        drawFramedButton(guiGraphics, secondButtonX(), buttonY(), label, isOnSecondButton(mouseX, mouseY));
    }

    private void clickSecondButton() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        if (this.viewOnly) {
            onClose();
        } else {
            minecraft.setScreen(new LeaderboardScreen(this));
        }
    }

    private long rankXp() {
        if (this.rankStamp != this.frameStamp) {
            this.rankStamp = this.frameStamp;
            this.rankXpCache = ClientRank.rankXpOf(this.data);
        }
        return this.rankXpCache;
    }

    private int rankBadgeX() {
        return this.width - RANK_BADGE_WIDTH - 8;
    }

    // 默认紧贴顶栏下面；顶栏下的操作提示（或等待同步）在窄屏、英文下会伸到右边，碰到徽章就整块挪到它们下面
    // 搜索框有内容时，框底下右对齐的用法提示正好落在徽章顶上，也要让开
    private int rankBadgeY() {
        int x = rankBadgeX();
        String hint = I18n.get(this.viewOnly ? "gui.albionmastery.hint_viewing" : "gui.albionmastery.hint");
        int hintRight = 10 + (int) Math.ceil(this.font.width(hint) * 0.75F);
        boolean blocked = hintRight + 6 > x;
        if (!blocked && !this.viewOnly && !ClientMasteryCache.isSynced()) {
            blocked = 10 + this.font.width(I18n.get("gui.albionmastery.not_synced")) + 6 > x;
        }
        if (blocked) {
            return HEADER_HEIGHT + 26;
        }
        if (hasSearchHint()) {
            return HEADER_HEIGHT + 4 + (int) Math.ceil(this.font.lineHeight * 0.75F) + 3;
        }
        return HEADER_HEIGHT + 4;
    }

    private boolean hasRankBadge() {
        return rankBadgeX() >= PANEL_WIDTH + 6;
    }

    private boolean isOnRankBadge(double mouseX, double mouseY) {
        if (!hasRankBadge()) {
            return false;
        }
        int x = rankBadgeX();
        int y = rankBadgeY();
        return mouseX >= x && mouseX <= x + RANK_BADGE_WIDTH && mouseY >= y && mouseY <= y + RANK_BADGE_HEIGHT;
    }

    private void drawRankBadge(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (!hasRankBadge()) {
            return;
        }
        int x = rankBadgeX();
        int y = rankBadgeY();
        int right = x + RANK_BADGE_WIDTH;
        int bottom = y + RANK_BADGE_HEIGHT;
        boolean hover = isOnRankBadge(mouseX, mouseY);
        long xp = rankXp();
        int rank = MasteryRank.rankFor(xp);
        int primary = RankEmblem.primaryColor(rank);

        guiGraphics.fill(x, y, right, bottom, hover ? MasteryPalette.PANEL_HOVER : MasteryPalette.PANEL);
        int border = hover ? MasteryPalette.GOLD : MasteryPalette.GOLD_DARK;
        guiGraphics.fill(x, y, right, y + 1, border);
        guiGraphics.fill(x, bottom - 1, right, bottom, border);
        guiGraphics.fill(right - 1, y, right, bottom, border);
        guiGraphics.fill(x, y, x + 2, bottom, primary);

        RankEmblem.draw(guiGraphics, rank, x + 4 + RANK_EMBLEM_SIZE / 2.0F, y + RANK_BADGE_HEIGHT / 2.0F,
                RANK_EMBLEM_SIZE, 1.0F, RankEmblem.clockSeconds());

        int textX = x + 8 + RANK_EMBLEM_SIZE;
        int textRight = right - 5;
        guiGraphics.drawString(this.font, trimToWidth(MasteryRank.name(rank).getString(), textRight - textX),
                textX, y + 4, primary, false);

        boolean max = rank >= MasteryRank.MAX_RANK;
        float progress = max ? 1.0F : MasteryRank.progress(xp);
        String rankLabel = I18n.get("gui.albionmastery.rank.badge.rank", rank);
        String percent = max ? I18n.get("gui.albionmastery.rank.badge.max")
                : (int) Math.floor(progress * 100.0F) + "%";
        float small = 0.75F;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(textX, y + 15, 0.0F);
        guiGraphics.pose().scale(small, small, 1.0F);
        int smallWidth = Math.round((textRight - textX) / small);
        guiGraphics.drawString(this.font, rankLabel, 0, 0, MasteryPalette.TEXT_DIM, false);
        guiGraphics.drawString(this.font, percent, smallWidth - this.font.width(percent), 0,
                MasteryPalette.TEXT_DIM, false);
        guiGraphics.pose().popPose();

        int barTop = bottom - 5;
        guiGraphics.fill(textX, barTop, textRight, barTop + 2, MasteryPalette.TRACK);
        int fillRight = textX + Math.round((textRight - textX) * progress);
        if (fillRight > textX) {
            guiGraphics.fill(textX, barTop, fillRight, barTop + 2, max ? MasteryPalette.GOLD_BRIGHT : primary);
        }
    }

    private void drawRankTooltip(GuiGraphics guiGraphics) {
        long xp = rankXp();
        int rank = MasteryRank.rankFor(xp);
        int primary = RankEmblem.primaryColor(rank);
        // 武器表可能上千条，只在悬停时数件数和等级合计，不每帧走
        long levelSum = 0L;
        int weapons = 0;
        for (MasteryData.WeaponRecord record : this.data.getWeaponsView().values()) {
            if (record.level > 0) {
                weapons++;
                levelSum += record.level;
            }
        }

        String name = MasteryRank.name(rank).getString();
        String rankLabel = I18n.get("gui.albionmastery.rank.badge.rank", rank);
        List<String> lines = new ArrayList<>();
        lines.add(I18n.get("gui.albionmastery.rank.tooltip.xp", groupDigits(xp)));
        boolean max = rank >= MasteryRank.MAX_RANK;
        if (max) {
            lines.add(I18n.get("gui.albionmastery.rank.tooltip.max"));
        } else {
            long need = MasteryRank.xpForRank(rank + 1);
            lines.add(I18n.get("gui.albionmastery.rank.tooltip.next",
                    MasteryRank.name(rank + 1).getString(), groupDigits(need)));
            lines.add(I18n.get("gui.albionmastery.rank.tooltip.remaining", groupDigits(need - xp)));
        }
        lines.add(I18n.get("gui.albionmastery.rank.tooltip.per_level", groupDigits(ClientRank.xpPerLevel())));
        lines.add(I18n.get("gui.albionmastery.rank.tooltip.weapons", weapons, groupDigits(levelSum)));
        lines.add(I18n.get("gui.albionmastery.rank.tooltip.click"));

        int width = this.font.width(name) + 6 + this.font.width(rankLabel);
        for (String line : lines) {
            width = Math.max(width, this.font.width(line));
        }
        int textHeight = (lines.size() + 1) * LINE - (LINE - this.font.lineHeight);
        int height = textHeight + TOOLTIP_PAD_Y * 2 + BAR_HEIGHT + 3;

        int x = Math.max(TOOLTIP_PAD_X + 2, rankBadgeX() + RANK_BADGE_WIDTH - TOOLTIP_PAD_X - width);
        int y = rankBadgeY() + RANK_BADGE_HEIGHT + 4;
        if (y + height > this.height) {
            y = Math.max(2, this.height - height - 2);
        }
        int left = x - TOOLTIP_PAD_X;
        int right = x + width + TOOLTIP_PAD_X;
        int top = y;
        int bottom = y + height;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 600.0F);
        guiGraphics.fill(left, top, right, bottom, MasteryPalette.PANEL);
        guiGraphics.fill(left, top, right, top + 1, MasteryPalette.EDGE);
        guiGraphics.fill(left, bottom - 1, right, bottom, MasteryPalette.EDGE);
        guiGraphics.fill(left, top, left + 1, bottom, MasteryPalette.GOLD_DARK);
        guiGraphics.fill(right - 1, top, right, bottom, MasteryPalette.GOLD_DARK);

        int cursor = y + TOOLTIP_PAD_Y;
        guiGraphics.drawString(this.font, name, x, cursor, primary, false);
        guiGraphics.drawString(this.font, rankLabel, x + this.font.width(name) + 6, cursor,
                MasteryPalette.TEXT_DIM, false);
        cursor += LINE;
        for (int i = 0; i < lines.size(); i++) {
            guiGraphics.drawString(this.font, lines.get(i), x, cursor,
                    i == 0 ? MasteryPalette.TEXT : MasteryPalette.TEXT_DIM, false);
            cursor += LINE;
        }
        float progress = max ? 1.0F : MasteryRank.progress(xp);
        int barTop = bottom - TOOLTIP_PAD_Y - BAR_HEIGHT;
        guiGraphics.fill(x, barTop, x + width, barTop + BAR_HEIGHT, MasteryPalette.TRACK);
        int fillRight = x + Math.round(width * progress);
        if (fillRight > x) {
            guiGraphics.fill(x, barTop, fillRight, barTop + BAR_HEIGHT, max ? MasteryPalette.GOLD_BRIGHT : primary);
        }
        guiGraphics.pose().popPose();
    }

    private static String groupDigits(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    // 取「整张图刚好放进屏幕」和「外圈节点至少 MIN_DEFAULT_NODE_PIXELS 像素」里大的：纯按整图适配，武器一多节点只剩两三个像素，认不出东西
    // 默认视角优先看清，看全貌自己往外滚（下限见 minZoom()）；以下几种改成直接看全貌：来源圈出了屏幕（一两千件武器）；
    // 三圈收小了的图（不到 240 件，见 NodeLayout.ringScaleFor）全貌下武器已有 FIT_NODE_PIXELS 像素，或类型圈出屏幕且武器还有 FIT_TYPE_RING_PIXELS 像素
    // 后两条不碰三圈没收小的图，它们的布局和打开的镜头照旧
    private double fitZoom() {
        double limit = Math.min(this.width, this.height) * 0.44D;
        double whole = limit / Math.max(1.0D, this.outerRadius);
        double readable = MIN_DEFAULT_NODE_PIXELS / Math.max(1.0D, this.weaponNodeRadius);
        double zoom = Math.max(whole, readable);
        // 图大到来源圈都在屏幕外时（一两千件武器），居中只能看到中心一个六边形和几条伸出屏幕的线
        // 这种图默认改看全貌：三个圈和分支名字都在，想看哪支双击过去
        if (this.sourceRingRadius * zoom > limit) {
            zoom = whole;
        }
        // 全貌下武器节点已有几个像素、或类型圈在「看清」的缩放下出了屏幕时直接看全貌：为看清把外圈裁掉，只剩中心和几个类型反而认不出是什么
        // 只管三圈收小了的图（不到 240 件）：更大的图界面一大（960×540 往上）类型圈照样出屏、全貌下武器也只有两三个像素，放开会改变打开的镜头
        // 类型圈这条还要全貌下武器认得出来，不然全貌只剩一圈彩点，不如先看清
        // 只看图多大不看来源数：原版近战、弓弩总在，装一两个武器模组就有三四个来源，按来源数卡会把最该放开的图挡在外面
        double wholePixels = whole * this.weaponNodeRadius;
        if (this.sourceCount > 0 && this.ringScale < 1.0D && wholePixels >= FIT_TYPE_RING_PIXELS
                && (wholePixels >= FIT_NODE_PIXELS
                || this.ringRadii[MasteryNode.Type.TYPE.ordinal()] * zoom > limit)) {
            zoom = whole;
        }
        return Mth.clamp(zoom * MasteryConfig.CLIENT.defaultZoom.get(), minZoom(), maxZoom());
    }

    private double framedZoom() {
        double whole = Math.min(this.width, this.height) * 0.44D / Math.max(1.0D, this.outerRadius);
        return Mth.clamp(Math.max(whole, contentFitZoom()), minZoom(), maxZoom());
    }

    // 按钮那一行要扣掉：圆盘左下角本来空着，但取景的包围盒是方的，内容会铺到底边两角（单来源摊 200° 时两头往下垂）
    // 不扣的话最下面那件武器会压在重置视角按钮底下
    private double frameAvailHeight() {
        return Math.max(60.0D, this.height - HEADER_HEIGHT - BUTTON_HEIGHT - 24.0D);
    }

    private double contentFitZoom() {
        double availWidth = Math.max(60.0D, this.width - 16.0D);
        double availHeight = frameAvailHeight();
        return Math.min(availWidth / Math.max(1.0D, this.contentMaxX - this.contentMinX),
                availHeight / Math.max(1.0D, this.contentMaxY - this.contentMinY));
    }

    // 两边用同一块可用区比，比出来的只是裁掉空档省下的部分，不会因为顶栏、留边把整盘的图也算成值得取景
    // 包围盒在图坐标里不变、窗口比例会变，所以每次用时现算
    private boolean useFramedView() {
        if (!this.contentFramed) {
            return false;
        }
        double availWidth = Math.max(60.0D, this.width - 16.0D);
        double availHeight = frameAvailHeight();
        double disc = Math.min(availWidth, availHeight) / (2.0D * Math.max(1.0D, this.outerRadius));
        return contentFitZoom() >= disc * FRAME_MIN_GAIN;
    }

    // 包围盒中心对准可用区的中心而不是整个窗口的中心；换算成屏幕中心对着哪个图坐标，是为了直接交给飞行动画
    private double framedCenterY(double zoom) {
        double offset = HEADER_HEIGHT + 6.0D + frameAvailHeight() / 2.0D - this.height / 2.0D;
        return (this.contentMinY + this.contentMaxY) / 2.0D - offset / zoom;
    }

    private void applyFramedView(boolean animate) {
        double zoom = Mth.clamp(framedZoom() * MasteryConfig.CLIENT.defaultZoom.get(), minZoom(), maxZoom());
        double centerX = (this.contentMinX + this.contentMaxX) / 2.0D;
        double centerY = framedCenterY(zoom);
        this.targetZoom = zoom;
        this.hasZoomAnchor = false;
        if (animate) {
            this.flyCenterX = centerX;
            this.flyCenterY = centerY;
            this.flying = true;
        } else {
            this.zoom = zoom;
            this.panX = -centerX * zoom;
            this.panY = -centerY * zoom;
            this.flying = false;
        }
    }

    private void updatePath() {
        this.pathNodes.clear();
        MasteryNode node = this.selected;
        while (node != null) {
            this.pathNodes.add(node);
            node = node.parent;
        }
    }

    private void rebuildNodes() {
        String previous = this.selected == null ? null : this.selected.identity();
        this.nodes = NodeLayout.build(this.sources);
        this.layoutTimeMs = Util.getMillis();

        this.outerRadius = 1.0D;
        this.focusRadius = 1.0D;
        this.weaponNodeRadius = 0.0D;
        int weaponNodes = 0;
        for (MasteryNode node : this.nodes) {
            double reach = Math.hypot(node.graphX, node.graphY) + node.radius;
            this.outerRadius = Math.max(this.outerRadius, reach);
            if (node.type == MasteryNode.Type.WEAPON) {
                weaponNodes++;
                this.weaponNodeRadius = Math.max(this.weaponNodeRadius, node.radius);
            } else {
                this.focusRadius = Math.max(this.focusRadius, reach);
            }
        }
        if (this.weaponNodeRadius <= 0.0D) {
            this.weaponNodeRadius = 22.0D;
        }
        this.ringScale = NodeLayout.ringScaleFor(Math.max(1, weaponNodes));

        this.searchHits.clear();
        java.util.Arrays.fill(this.ringRadii, 0.0D);
        for (MasteryNode node : this.nodes) {
            int index = node.type.ordinal();
            this.ringRadii[index] = Math.max(this.ringRadii[index],
                    Math.hypot(node.graphX, node.graphY));
        }
        this.sourceRingRadius = this.ringRadii[MasteryNode.Type.SOURCE.ordinal()];
        this.sourceCount = 0;
        this.typeCount = 0;
        for (MasteryNode node : this.nodes) {
            if (node.type == MasteryNode.Type.SOURCE) {
                this.sourceCount++;
            } else if (node.type == MasteryNode.Type.TYPE) {
                this.typeCount++;
            }
        }
        updateContentFrame();
        updateCenterRing();
        this.minTypeSpacing = Double.POSITIVE_INFINITY;
        for (MasteryNode node : this.nodes) {
            if (node.type != MasteryNode.Type.TYPE) {
                continue;
            }
            for (MasteryNode other : this.nodes) {
                if (other != node && other.type == MasteryNode.Type.TYPE) {
                    this.minTypeSpacing = Math.min(this.minTypeSpacing,
                            Math.hypot(other.graphX - node.graphX, other.graphY - node.graphY));
                }
            }
        }
        this.selected = null;
        if (previous != null) {
            for (MasteryNode node : this.nodes) {
                if (node.identity().equals(previous)) {
                    this.selected = node;
                    break;
                }
            }
        }
    }

    // 平常放在来源圈的 CENTER_RING_SHARE 倍；武器少时三圈收小，这个比例落到一百零几，会压在总览节点上（悬停放大后外沿约 120），改放到总览外沿和来源内沿正中间
    // 只按图坐标里的节点半径算、不看缩放，滚轮缩放时环不会跳
    private void updateCenterRing() {
        double infoRadius = 0.0D;
        double sourceRadius = 0.0D;
        for (MasteryNode node : this.nodes) {
            if (node.type == MasteryNode.Type.INFO) {
                infoRadius = Math.max(infoRadius, node.radius);
            } else if (node.type == MasteryNode.Type.SOURCE) {
                sourceRadius = Math.max(sourceRadius, node.radius);
            }
        }
        double radius = this.sourceRingRadius * CENTER_RING_SHARE;
        // 悬停时节点最多放大 14%（见 drawGraph）；环本身朝里还有约 2 的半宽
        double infoOuter = infoRadius * 1.14D;
        if (radius - 2.0D <= infoOuter) {
            radius = (infoOuter + this.sourceRingRadius - sourceRadius) / 2.0D;
        }
        this.centerRingRadius = radius;
    }

    // 来源 / 类型节点下面还挂着名字，包围盒按 1.5 倍半径留边
    // 底边至少到来源圈的 0.55 倍，把中心的缺口环带进来，盘心不贴着屏幕底边
    private void updateContentFrame() {
        this.contentFramed = false;
        if (this.sourceCount <= 0) {
            return;
        }
        List<Double> angles = new ArrayList<>();
        for (MasteryNode node : this.nodes) {
            if (node.type == MasteryNode.Type.WEAPON) {
                angles.add(Math.atan2(node.graphY, node.graphX));
            }
        }
        if (angles.isEmpty()) {
            return;
        }
        angles.sort(null);
        double widest = 0.0D;
        for (int i = 0; i < angles.size(); i++) {
            double next = i + 1 < angles.size() ? angles.get(i + 1) : angles.get(0) + Math.PI * 2.0D;
            widest = Math.max(widest, next - angles.get(i));
        }
        if (widest <= Math.toRadians(FRAME_EMPTY_ARC_DEG)) {
            return;
        }
        this.contentFramed = true;
        this.contentMinX = Double.MAX_VALUE;
        this.contentMinY = Double.MAX_VALUE;
        this.contentMaxX = -Double.MAX_VALUE;
        this.contentMaxY = -Double.MAX_VALUE;
        for (MasteryNode node : this.nodes) {
            double pad = node.type == MasteryNode.Type.WEAPON ? node.radius : node.radius * 1.5D;
            this.contentMinX = Math.min(this.contentMinX, node.graphX - pad);
            this.contentMaxX = Math.max(this.contentMaxX, node.graphX + pad);
            this.contentMinY = Math.min(this.contentMinY, node.graphY - pad);
            this.contentMaxY = Math.max(this.contentMaxY, node.graphY + pad);
        }
        this.contentMaxY = Math.max(this.contentMaxY, this.sourceRingRadius * 0.55D);
    }

    private void resetView() {
        if (useFramedView()) {
            applyFramedView(true);
            return;
        }
        this.panX = 0.0D;
        this.panY = 0.0D;
        this.targetZoom = fitZoom();
        this.hasZoomAnchor = false;
        this.flying = false;
    }

    // 来源节点收进这一支所有类型（类型名字是这一层的路标，武器不算，否则一支大的和全貌没区别）；类型节点收进它底下的武器，
    // 武器不小于 FLY_TYPE_NODE_PIXELS 像素半径，排太长就先看中间段；武器节点放到 FOCUS_NODE_PIXELS 半径居中
    // 一两千件武器的图从全貌拖到某一把要滚二三十格、拖十几下，双击一支、双击一个类型、单击武器三下就到
    private void flyTo(MasteryNode node) {
        double zoom;
        double centerX;
        double centerY;
        switch (node.type) {
            case WEAPON -> {
                zoom = focusZoom();
                centerX = node.graphX;
                centerY = node.graphY;
            }
            case INFO -> {
                if (useFramedView()) {
                    // 外圈空着一大段的图，全貌就是对准内容，空的那段不占屏幕
                    zoom = framedZoom();
                    centerX = (this.contentMinX + this.contentMaxX) / 2.0D;
                    centerY = framedCenterY(zoom);
                } else {
                    zoom = Mth.clamp(minZoom() / MIN_ZOOM_WHOLE_FACTOR, minZoom(), maxZoom());
                    centerX = 0.0D;
                    centerY = 0.0D;
                }
            }
            default -> {
                MasteryNode.Type wanted = node.type == MasteryNode.Type.SOURCE
                        ? MasteryNode.Type.TYPE : MasteryNode.Type.WEAPON;
                double minX = Double.MAX_VALUE;
                double minY = Double.MAX_VALUE;
                double maxX = -Double.MAX_VALUE;
                double maxY = -Double.MAX_VALUE;
                int count = 0;
                for (MasteryNode other : this.nodes) {
                    if (other.type != wanted || !isDescendant(other, node)) {
                        continue;
                    }
                    minX = Math.min(minX, other.graphX - other.radius);
                    minY = Math.min(minY, other.graphY - other.radius);
                    maxX = Math.max(maxX, other.graphX + other.radius);
                    maxY = Math.max(maxY, other.graphY + other.radius);
                    count++;
                }
                if (count == 0) {
                    zoom = focusZoom();
                    centerX = node.graphX;
                    centerY = node.graphY;
                    break;
                }
                double availWidth = Math.max(60.0D, this.width - PANEL_WIDTH - 24.0D);
                double availHeight = Math.max(60.0D, this.height - HEADER_HEIGHT - BUTTON_HEIGHT - 30.0D);
                double boxWidth = Math.max(1.0D, maxX - minX);
                double boxHeight = Math.max(1.0D, maxY - minY);
                zoom = Math.min(availWidth / boxWidth, availHeight / boxHeight) * FLY_FIT_FACTOR;
                if (node.type == MasteryNode.Type.TYPE) {
                    zoom = Math.max(zoom, FLY_TYPE_NODE_PIXELS / Math.max(1.0D, this.weaponNodeRadius));
                }
                zoom = Mth.clamp(zoom, minZoom(), maxZoom());
                centerX = (minX + maxX) / 2.0D;
                centerY = (minY + maxY) / 2.0D;
            }
        }
        this.targetZoom = zoom;
        this.flyCenterX = centerX;
        this.flyCenterY = centerY;
        this.flying = true;
        this.hasZoomAnchor = false;
    }

    private static boolean isDescendant(MasteryNode node, MasteryNode ancestor) {
        MasteryNode current = node.parent;
        while (current != null) {
            if (current == ancestor) {
                return true;
            }
            current = current.parent;
        }
        return false;
    }

    private double baseX() {
        // 面板是浮在左侧的覆盖层，不参与居中计算，否则开关面板时整张图会跳
        return this.width / 2.0D;
    }

    private double baseY() {
        return this.height / 2.0D;
    }

    private double toScreenX(double graphX) {
        return baseX() + this.panX + graphX * this.zoom;
    }

    // 画节点、图标、文字和鼠标命中都走这一个方法，几处尺寸才一致
    private double screenRadius(MasteryNode node) {
        double radius = node.radius * this.zoom;
        double floor = switch (node.type) {
            case INFO -> this.infoFloor;
            case SOURCE -> this.sourceFloor;
            case TYPE -> this.typeFloor;
            default -> 0.0D;
        };
        return Math.max(radius, floor);
    }

    // 来源 / 类型节点本体有屏幕半径下限，图标完全跟着走的话全貌下会显得异常肥，和中心抢眼
    // 只按「真实缩放半径 / 最终屏幕半径」看下限介入了多少来缩图标，不动点击范围、等级牌和文字
    private float iconScaleFor(MasteryNode node, float screenRadius) {
        float minScale = switch (node.type) {
            case SOURCE -> SOURCE_ICON_MIN_SCALE;
            case TYPE -> TYPE_ICON_MIN_SCALE;
            default -> 1.0F;
        };
        if (minScale >= 1.0F || screenRadius <= 0.0F) {
            return 1.0F;
        }

        float naturalRadius = (float) (node.radius * this.zoom);
        float naturalShare = Mth.clamp(naturalRadius / screenRadius, 0.0F, 1.0F);
        // 不用线性插值：线性会让图标刚一放大就回弹得太快，压一下低端让全貌那段更克制
        float easedShare = (float) Math.pow(naturalShare, 1.05D);
        return minScale + (1.0F - minScale) * easedShare;
    }

    // 来源 / 类型图标压得太小时，六边形壳还在、里面却像贴了张小缩略图；远景只把图标内容轻轻放大，不去重做黑底和描边
    private float iconFillFor(MasteryNode node, float screenRadius) {
        if ((node.type != MasteryNode.Type.SOURCE && node.type != MasteryNode.Type.TYPE)
                || screenRadius <= 0.0F) {
            return 1.0F;
        }
        float naturalRadius = (float) (node.radius * this.zoom);
        float naturalShare = Mth.clamp(naturalRadius / screenRadius, 0.0F, 1.0F);
        float farZoom = 1.0F - naturalShare;
        float maxBoost = node.type == MasteryNode.Type.SOURCE ? 0.10F : 0.14F;
        return 1.0F + maxBoost * farZoom;
    }

    // 最小缩放时主要看结构，光环、流光、轨道点收一收，放大后再慢慢放回来；返回值约 0.3 ~ 1.0
    private float effectScaleForFarZoom() {
        double min = minZoom();
        double full = Math.min(maxZoom(), min * 2.2D);
        if (full <= min + 1.0E-6D) {
            return 1.0F;
        }
        float progress = (float) ((this.zoom - min) / (full - min));
        progress = Mth.clamp(progress, 0.0F, 1.0F);
        float eased = (float) Math.pow(progress, 0.85D);
        return 0.30F + 0.70F * eased;
    }

    // 下限取「固定上限」和「相邻两圈屏幕间距 × 份额」里小的：图缩得越小圈越挤，下限跟着缩，圈间才留得出看得见连线的空当
    private void updateRadiusFloors() {
        double centerGap = this.sourceRingRadius * this.zoom;
        double typeRing = this.ringRadii[MasteryNode.Type.TYPE.ordinal()];
        double weaponRing = this.ringRadii[MasteryNode.Type.WEAPON.ordinal()];
        double midGap = Math.max(0.0D, typeRing - this.sourceRingRadius) * this.zoom;
        double outerGap = Math.max(0.0D, weaponRing - typeRing) * this.zoom;
        // 没有来源（图是空的）时圈距都是 0，下限也是 0，只剩真实尺寸
        this.infoFloor = Math.min(INFO_MIN_SCREEN_RADIUS, centerGap * INFO_FLOOR_SHARE);
        this.sourceFloor = Math.min(SOURCE_MIN_SCREEN_RADIUS,
                Math.min(centerGap, midGap > 0.0D ? midGap : centerGap) * SOURCE_FLOOR_SHARE);
        this.typeFloor = Math.min(TYPE_MIN_SCREEN_RADIUS,
                Math.min(midGap, outerGap > 0.0D ? outerGap : midGap) * TYPE_FLOOR_SHARE);
    }

    private double toScreenY(double graphY) {
        return baseY() + this.panY + graphY * this.zoom;
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // 界面自己铺底，不要原版的模糊和菜单背景；super.render 开头会调这里，不覆盖的话背景会盖在内容上面
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // 鼠标在界面大小按钮或它的卡片上时，底下的东西都不算悬停
        this.scaleKnob.place(scaleKnobX(), buttonY(), BUTTON_HEIGHT);
        int realMouseX = mouseX;
        int realMouseY = mouseY;
        if (this.scaleKnob.contains(mouseX, mouseY)) {
            mouseX = -10000;
            mouseY = -10000;
        }
        this.mouseXNow = mouseX;
        this.mouseYNow = mouseY;
        this.frameStamp++;
        long now = Util.getMillis();
        float delta = Math.min(0.1F, (now - this.lastFrameMs) / 1000.0F);
        this.lastFrameMs = now;
        this.frameProgress = null;
        this.frameAggregates.clear();

        double before = this.zoom;
        float ease = 1.0F - (float) Math.exp(-16.0F * delta);
        this.zoom += (this.targetZoom - this.zoom) * ease;
        if (this.flying) {
            // 平移随当前缩放走：缩放还在逼近时要一直对准同一个图坐标，否则飞到一半画面会先偏出去再飘回来
            double wantX = -this.flyCenterX * this.zoom;
            double wantY = -this.flyCenterY * this.zoom;
            this.panX += (wantX - this.panX) * ease;
            this.panY += (wantY - this.panY) * ease;
            if (Math.abs(this.targetZoom - this.zoom) < 1.0E-4D
                    && Math.abs(wantX - this.panX) < 0.05D && Math.abs(wantY - this.panY) < 0.05D) {
                this.zoom = this.targetZoom;
                this.panX = wantX;
                this.panY = wantY;
                this.flying = false;
            }
        } else if (this.hasZoomAnchor) {
            // 每帧把锚点钉回原位：只在滚轮那一下按目标缩放算一次平移的话，缩放是逐帧逼近的，中间每帧的缩放和平移对不上，画面会一路飘偏
            this.panX = this.anchorScreenX - baseX() - this.anchorGraphX * this.zoom;
            this.panY = this.anchorScreenY - baseY() - this.anchorGraphY * this.zoom;
            if (Math.abs(this.targetZoom - this.zoom) < 1.0E-4D && Math.abs(this.zoom - before) < 1.0E-5D) {
                this.zoom = this.targetZoom;
                this.hasZoomAnchor = false;
            }
        }

        updateRadiusFloors();
        MasteryPalette.drawBackground(guiGraphics, this.width, this.height);
        this.hovered = pickNode(mouseX, mouseY);
        for (MasteryNode node : this.nodes) {
            float target = node == this.hovered ? 1.0F : 0.0F;
            node.hoverAnim += (target - node.hoverAnim) * (1.0F - (float) Math.exp(-16.0F * delta));
        }

        // GuiGraphics 批量提交，先冲刷掉背景再插入自绘的三角形
        guiGraphics.flush();
        drawGraph(guiGraphics, now);

        drawNodeIcons(guiGraphics, now);
        // 文字层一次提交：drawString 默认每次都立刻刷缓冲，上千个节点每个六七行字一帧就是几千次 draw call，包进 drawManaged 只在最后刷一次
        guiGraphics.drawManaged(() -> drawNodeOverlays(guiGraphics, now));
        if (this.selected != null) {
            drawPanel(guiGraphics);
        }
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 350.0F);
        drawSearchHighlights(guiGraphics, now);
        guiGraphics.pose().popPose();
        drawHeader(guiGraphics);
        if (this.searchBox != null) {
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, 600.0F);
            drawSearchFrame(guiGraphics, now);
            this.searchBox.render(guiGraphics, mouseX, mouseY, partialTick);
            guiGraphics.pose().popPose();
        }
        // 抬到物品图标上面：renderItem 自带 150 以上的深度，按钮画在 0 层的话节点飘到按钮底下时图标会压在字上
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 600.0F);
        drawResetButton(guiGraphics, mouseX, mouseY);
        drawSecondButton(guiGraphics, mouseX, mouseY);
        drawRankBadge(guiGraphics, mouseX, mouseY);
        guiGraphics.pose().popPose();

        super.render(guiGraphics, mouseX, mouseY, partialTick);

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 800.0F);
        this.scaleKnob.render(guiGraphics, realMouseX, realMouseY);
        guiGraphics.pose().popPose();

        if (this.hovered != null && this.hovered != this.selected) {
            drawHoverTooltip(guiGraphics, this.hovered, mouseX, mouseY);
        }
        if (isOnRankBadge(mouseX, mouseY)) {
            drawRankTooltip(guiGraphics);
        }
    }

    private float appearOf(MasteryNode node, long now) {
        // 选中的那条链立刻出现不排队：对着武器按 B 打开时要看的就是这几个节点，等一秒才冒出来没有道理
        float delay = this.pathNodes.contains(node) ? 0.0F : node.appearDelayMs;
        float elapsed = (now - this.layoutTimeMs) - delay;
        if (elapsed <= 0.0F) {
            return 0.0F;
        }
        float t = Math.min(1.0F, elapsed / APPEAR_MS);
        float inv = t - 1.0F;
        return 1.0F + inv * inv * (2.70158F * inv + 1.70158F);
    }

    private void drawGraph(GuiGraphics guiGraphics, long now) {
        Matrix4f matrix = guiGraphics.pose().last().pose();
        BufferBuilder buffer = RenderUtil.begin();
        drawGuideRings(buffer, matrix, now);
        // 选中具体分支才压暗其余部分；选中总览等于没筛选，不该把全屏压灰
        boolean focusing = this.selected != null && this.selected.type != MasteryNode.Type.INFO;
        // 每帧读一次，别在几百个节点的循环里反复取
        int maxLevel = ClientMasteryCache.snapshot().maxLevel;

        // 弧线连线（只有一个来源时）从来源两侧出发，往同一边去的几条在来源圈上共用一段弧，后画的会盖住先画的
        // 所以分三遍画：锁定的、解锁的、选中链路，高亮不被暗线盖住；直线只在端点相交，第一遍画完
        int passes = this.sourceCount == 1 ? 3 : 1;
        for (int pass = 0; pass < passes; pass++) {
            for (MasteryNode node : this.nodes) {
                if (node.parent == null) {
                    continue;
                }
                boolean arc = isArcLink(node);
                if (!arc && pass > 0) {
                    continue;
                }
                float appear = Mth.clamp(appearOf(node, now), 0.0F, 1.0F);
                if (appear <= 0.0F) {
                    continue;
                }
                float x1 = (float) toScreenX(node.parent.graphX);
                float y1 = (float) toScreenY(node.parent.graphY);
                float x2 = (float) toScreenX(node.graphX);
                float y2 = (float) toScreenY(node.graphY);
                // 整段在屏幕外就跳过：上千件武器时这个循环是最大的开销，放大到看清细节时视野里通常只剩几十条线
                if (!arc && isSegmentOffScreen(x1, y1, x2, y2)) {
                    continue;
                }

                boolean unlocked = levelOf(node) > 0 || !node.hasMastery();
                boolean onPath = focusing && this.pathNodes.contains(node);
                if (arc && passes > 1 && (onPath ? 2 : (unlocked ? 1 : 0)) != pass) {
                    continue;
                }
                int base = onPath ? MasteryPalette.GOLD_BRIGHT
                        : (unlocked ? MasteryPalette.LINE : MasteryPalette.LINE_LOCKED);
                float lineAlpha = appear * (focusing && !onPath ? 0.22F : 1.0F);
                float lineWidth = (float) Math.max(1.0D, (onPath ? 2.6D : 1.4D) * this.zoom);
                if (arc) {
                    drawArcLink(buffer, matrix, node, appear, lineWidth, RenderUtil.withAlpha(base, lineAlpha));
                    continue;
                }
                float gx = x1 + (x2 - x1) * appear;
                float gy = y1 + (y2 - y1) * appear;
                RenderUtil.line(buffer, matrix, x1, y1, gx, gy, lineWidth,
                        RenderUtil.withAlpha(base, lineAlpha));
            }
        }

        for (MasteryNode node : this.nodes) {
            float appear = appearOf(node, now);
            if (appear <= 0.01F) {
                continue;
            }
            float scale = Mth.clamp(appear, 0.0F, 1.15F) * (1.0F + node.hoverAnim * 0.14F);
            float radius = (float) screenRadius(node) * scale;
            float sx = (float) toScreenX(node.graphX);
            float sy = (float) toScreenY(node.graphY);
            if (isOffScreen(sx, sy, radius + 40.0F)) {
                continue;
            }
            float dim = focusing && !this.pathNodes.contains(node) ? 0.35F : 1.0F;
            drawNodeShape(buffer, matrix, node, sx, sy, radius, now, dim);
            drawMaxedAura(buffer, matrix, node, sx, sy, radius, now, dim, maxLevel);
        }

        drawPathFlow(buffer, matrix, now);
        drawSelectionOrbit(buffer, matrix, now);
        RenderUtil.end();
    }

    private void drawGuideRings(BufferBuilder buffer, Matrix4f matrix, long now) {
        float cx = (float) toScreenX(0.0D);
        float cy = (float) toScreenY(0.0D);
        float effectScale = effectScaleForFarZoom();
        for (double radius : this.ringRadii) {
            if (radius <= 0.0D) {
                continue;
            }
            float screen = (float) (radius * this.zoom);
            // 缩得太小几圈会叠成一坨，不画
            if (screen < 40.0F || isOffScreen(cx, cy, screen + 40.0F)) {
                continue;
            }
            float width = Math.max(0.6F, 1.2F * (float) this.zoom);
            RenderUtil.ring(buffer, matrix, cx, cy, screen - width, screen + width,
                    RenderUtil.withAlpha(MasteryPalette.GOLD_DARK, 0.12F + 0.18F * effectScale),
                    0.0D, Math.PI * 2.0D);
        }

        float base = (float) (this.centerRingRadius * this.zoom);
        if (this.sourceRingRadius > 0.0D && base >= 24.0F
                && !isOffScreen(cx, cy, base + 30.0F)) {
            float ringWidth = Math.max(1.0F, 2.0F * (float) this.zoom);
            RenderUtil.ring(buffer, matrix, cx, cy, base - ringWidth, base + ringWidth,
                    RenderUtil.withAlpha(MasteryPalette.GOLD_DARK, (0.18F + 0.27F * effectScale)),
                    0.0D, Math.PI * 2.0D);
            double spin = now / 5200.0D;
            for (int i = 0; i < CENTER_ARCS; i++) {
                double start = spin + i * (Math.PI * 2.0D / CENTER_ARCS);
                RenderUtil.ring(buffer, matrix, cx, cy, base + ringWidth * 2.0F,
                        base + ringWidth * 4.0F,
                        RenderUtil.withAlpha(MasteryPalette.GOLD, (0.12F + 0.23F * effectScale)),
                        start, Math.PI / CENTER_ARCS);
            }
        }
    }

    private void drawMaxedAura(BufferBuilder buffer, Matrix4f matrix, MasteryNode node,
                               float sx, float sy, float radius, long now, float dim,
                               int maxLevel) {
        // 缩得很小时满屏光环看不清又费性能，不画
        if (radius < 4.0F || !node.hasMastery() || levelOf(node) < maxLevel) {
            return;
        }
        float effectScale = effectScaleForFarZoom();
        // 自己满级是金光；从这个节点一路到中心全满（武器节点就是外圈、中圈、内圈全满）换白金
        // 整套界面只用金色系，完满就是金色里最白最亮的一档，不引入别的颜色
        boolean chain = chainMaxed(node, maxLevel);
        int bright = chain ? MasteryPalette.GOLD_WHITE : MasteryPalette.GOLD_BRIGHT;
        int soft = chain ? MasteryPalette.GOLD_BRIGHT : MasteryPalette.GOLD;

        float breathe = 0.5F + 0.5F * (float) Math.sin(now / 700.0D + node.graphX * 0.01D);
        float auraSpread = 0.45F + 0.55F * effectScale;
        RenderUtil.polygonOutline(buffer, matrix,
                RenderUtil.hexagon(sx, sy, radius + (4.0F + breathe * 2.0F) * auraSpread),
                Math.max(1.0F, radius * (0.03F + 0.03F * effectScale)),
                RenderUtil.withAlpha(bright, (0.08F + (0.17F + 0.25F * breathe) * effectScale) * dim));
        RenderUtil.polygonOutline(buffer, matrix,
                RenderUtil.hexagon(sx, sy, radius + (9.0F + (1.0F - breathe) * 3.0F) * auraSpread),
                Math.max(1.0F, radius * (0.02F + 0.02F * effectScale)),
                RenderUtil.withAlpha(soft, (0.04F + (0.08F + 0.14F * (1.0F - breathe)) * effectScale) * dim));

        // 太小时星点会挤成一坨，省掉
        if (radius < 8.0F || effectScale < 0.45F) {
            return;
        }
        int stars = chain ? MAXED_STARS + 2 : MAXED_STARS;
        double spin = now / (chain ? 1400.0D : 1800.0D) + node.graphY * 0.004D;
        float star = Math.max(1.0F, radius * (0.09F + 0.07F * effectScale));
        for (int i = 0; i < stars; i++) {
            double angle = spin + i * (Math.PI * 2.0D / stars);
            float orbit = radius + (4.0F + 3.0F * effectScale);
            float px = sx + (float) (Math.cos(angle) * orbit);
            float py = sy + (float) (Math.sin(angle) * orbit);
            RenderUtil.polygon(buffer, matrix, RenderUtil.hexagon(px, py, star),
                    RenderUtil.withAlpha(bright, (0.12F + (0.20F + 0.22F * breathe) * effectScale) * dim));
        }
        if (chain) {
            RenderUtil.polygonOutline(buffer, matrix,
                    RenderUtil.hexagon(sx, sy, radius + (10.0F + breathe * 2.0F) * auraSpread),
                    Math.max(1.0F, radius * (0.015F + 0.015F * effectScale)),
                    RenderUtil.withAlpha(MasteryPalette.GOLD_WHITE, (0.03F + (0.04F + 0.06F * breathe) * effectScale) * dim));
        }
    }

    // 只有确认自己满级的节点才会调到这里，所以这条链平均只多查一两次表
    private boolean chainMaxed(MasteryNode node, int maxLevel) {
        for (MasteryNode current = node; current != null; current = current.parent) {
            if (current.hasMastery() && levelOf(current) < maxLevel) {
                return false;
            }
        }
        return true;
    }

    // 只在选中具体分支时画：选中总览等于没筛选，全图跑光点只会晃眼
    private void drawPathFlow(BufferBuilder buffer, Matrix4f matrix, long now) {
        if (this.selected == null || this.selected.type == MasteryNode.Type.INFO) {
            return;
        }
        float effectScale = effectScaleForFarZoom();
        if (effectScale < 0.35F) {
            return;
        }
        float dotSize = (float) Math.max(1.2D, 3.2D * this.zoom * (0.55F + 0.45F * effectScale));
        for (MasteryNode node : this.pathNodes) {
            if (node.parent == null) {
                continue;
            }
            float x1 = (float) toScreenX(node.parent.graphX);
            float y1 = (float) toScreenY(node.parent.graphY);
            float x2 = (float) toScreenX(node.graphX);
            float y2 = (float) toScreenY(node.graphY);
            boolean arc = isArcLink(node);
            for (int i = 0; i < FLOW_DOTS; i++) {
                double phase = (now / 1400.0D + (double) i / FLOW_DOTS) % 1.0D;
                float px;
                float py;
                if (arc) {
                    double[] point = arcLinkPoint(node, phase);
                    px = (float) toScreenX(point[0]);
                    py = (float) toScreenY(point[1]);
                } else {
                    px = x1 + (x2 - x1) * (float) phase;
                    py = y1 + (y2 - y1) * (float) phase;
                }
                // 两头淡、中间亮，光点不会在节点上突然出现又突然消失
                float fade = (float) Math.sin(phase * Math.PI);
                RenderUtil.polygon(buffer, matrix, RenderUtil.hexagon(px, py, dotSize),
                        RenderUtil.withAlpha(MasteryPalette.GOLD_BRIGHT,
                                (0.04F + (0.11F + 0.50F * fade) * effectScale)));
            }
        }
    }

    private void drawSelectionOrbit(BufferBuilder buffer, Matrix4f matrix, long now) {
        if (this.selected == null) {
            return;
        }
        float effectScale = effectScaleForFarZoom();
        if (effectScale < 0.30F) {
            return;
        }
        float sx = (float) toScreenX(this.selected.graphX);
        float sy = (float) toScreenY(this.selected.graphY);
        float orbit = (float) screenRadius(this.selected) + (4.0F + 6.0F * effectScale);
        if (isOffScreen(sx, sy, orbit + 20.0F)) {
            return;
        }
        float dotSize = (float) Math.max(1.1D, 2.6D * this.zoom * (0.60F + 0.40F * effectScale));
        double spin = now / 2600.0D;
        for (int i = 0; i < ORBIT_DOTS; i++) {
            double angle = spin + i * (Math.PI * 2.0D / ORBIT_DOTS);
            float px = sx + (float) (Math.cos(angle) * orbit);
            float py = sy + (float) (Math.sin(angle) * orbit);
            float breathe = 0.55F + 0.45F * (float) Math.sin(now / 420.0D + i);
            RenderUtil.polygon(buffer, matrix, RenderUtil.hexagon(px, py, dotSize * breathe),
                    RenderUtil.withAlpha(MasteryPalette.GOLD_BRIGHT,
                            0.08F + (0.18F + 0.34F * breathe) * effectScale));
        }
    }

    private void drawNodeShape(BufferBuilder buffer, Matrix4f matrix, MasteryNode node,
                               float sx, float sy, float radius, long now, float dim) {
        boolean unlocked = !node.hasMastery() || levelOf(node) > 0;
        float[][] hex = RenderUtil.hexagon(sx, sy, radius);

        // 缩到两三个像素时底板、进度、描边糊成同一个点，只画实心六边形：几千个节点全在视野里时，少画三份就是少三分之二的顶点
        if (radius < TINY_NODE_RADIUS && node != this.selected && node.hoverAnim < 0.01F) {
            RenderUtil.polygon(buffer, matrix, hex, RenderUtil.withAlpha(
                    unlocked ? MasteryPalette.GOLD : MasteryPalette.GOLD_DARK, dim));
            return;
        }

        if (node == this.selected) {
            // 选中的外环在最小缩放时收一点，免得一眼只剩特效在跳
            float pulse = 0.5F + 0.5F * (float) Math.sin(now / 420.0D);
            float effectScale = effectScaleForFarZoom();
            RenderUtil.polygonOutline(buffer, matrix,
                    RenderUtil.hexagon(sx, sy, radius + (3.0F + 4.0F * effectScale)),
                    1.2F + 0.8F * effectScale,
                    RenderUtil.withAlpha(MasteryPalette.GOLD_BRIGHT,
                            0.08F + (0.14F + 0.36F * pulse) * effectScale));
        }

        // 底板外扩不能固定 3px：全貌下节点只剩十来像素，固定 3px 占掉半径两三成，像每个节点套了黑轮胎
        // 跟屏幕半径一起缩，近景仍厚重，远景自动收细
        float backplatePadding = nodeBackplatePadding(node, radius);
        RenderUtil.polygon(buffer, matrix,
                RenderUtil.hexagon(sx, sy, radius + backplatePadding),
                MasteryPalette.NODE_BACKPLATE);
        RenderUtil.polygon(buffer, matrix, hex,
                unlocked ? MasteryPalette.NODE_FILL : MasteryPalette.NODE_FILL_LOCKED);

        // 同原作的命运板：等级进度从底部往上填满六边形
        double progress = progressOf(node);
        if (progress > 0.0D) {
            float top = sy + radius - (float) (2.0D * radius * progress);
            RenderUtil.polygonClippedBelow(buffer, matrix, hex, top,
                    RenderUtil.withAlpha(MasteryPalette.PROGRESS, 0.55F * dim));
        }

        int outline;
        if (node == this.selected) {
            outline = MasteryPalette.GOLD_BRIGHT;
        } else if (node.hoverAnim > 0.01F) {
            outline = RenderUtil.lerpColor(
                    unlocked ? MasteryPalette.GOLD : MasteryPalette.GOLD_DARK,
                    MasteryPalette.GOLD_BRIGHT, node.hoverAnim);
        } else {
            outline = unlocked ? MasteryPalette.GOLD : MasteryPalette.GOLD_DARK;
        }
        RenderUtil.polygonOutline(buffer, matrix, hex, nodeOutlineWidth(node, radius),
                RenderUtil.withAlpha(outline, dim));
    }

    // 固定外扩 3px 在武器特别多、整图缩得很小时相对节点会变得很粗，所以按屏幕半径算
    // 中心总览稍厚，维持视觉重心，其余层更克制
    private float nodeBackplatePadding(MasteryNode node, float radius) {
        return switch (node.type) {
            case INFO -> Mth.clamp(radius * 0.10F, 1.1F, 3.0F);
            case SOURCE -> Mth.clamp(radius * 0.068F, 0.58F, 2.1F);
            case TYPE -> Mth.clamp(radius * 0.062F, 0.50F, 1.9F);
            case WEAPON -> Mth.clamp(radius * 0.080F, 0.55F, 2.0F);
        };
    }

    // 同样不能用固定 1.2px 下限，否则全貌下节点越小描边占比越大
    // 按层级给较低的下限，远景仍看得出六边形轮廓，又不会黑金边糊成粗圈
    private float nodeOutlineWidth(MasteryNode node, float radius) {
        return switch (node.type) {
            case INFO -> Mth.clamp(radius * 0.09F, 0.85F, 2.5F);
            case SOURCE -> Mth.clamp(radius * 0.068F, 0.50F, 1.8F);
            case TYPE -> Mth.clamp(radius * 0.062F, 0.46F, 1.65F);
            case WEAPON -> Mth.clamp(radius * 0.080F, 0.45F, 1.6F);
        };
    }

    // 只画屏幕内且半径够大的节点：TACZ 枪械的自定义 3D 渲染逐个开销不小，缩远了本来也糊成一团
    private void drawNodeIcons(GuiGraphics guiGraphics, long now) {
        if (!MasteryConfig.CLIENT.renderItemIcons.get()) {
            return;
        }
        List<MasteryNode> candidates = new ArrayList<>();
        for (MasteryNode node : this.nodes) {
            if (Mth.clamp(appearOf(node, now), 0.0F, 1.0F) <= 0.05F) {
                continue;
            }
            float radius = (float) screenRadius(node) * (1.0F + node.hoverAnim * 0.14F);
            if (radius < ICON_MIN_SCREEN_RADIUS) {
                continue;
            }
            float sx = (float) toScreenX(node.graphX);
            float sy = (float) toScreenY(node.graphY);
            if (isOffScreen(sx, sy, radius + 20.0F)) {
                continue;
            }
            candidates.add(node);
        }
        if (candidates.size() > MAX_ICONS_PER_FRAME) {
            // 距离先算好再排：放在比较器里，每比较一次就重算两个节点的屏幕坐标，节点上千时排一次就是几千次多余的坐标变换
            double centerX = baseX();
            double centerY = baseY();
            record Ranked(MasteryNode node, double distance) {
            }
            List<Ranked> ranked = new ArrayList<>(candidates.size());
            for (MasteryNode node : candidates) {
                double dx = toScreenX(node.graphX) - centerX;
                double dy = toScreenY(node.graphY) - centerY;
                ranked.add(new Ranked(node, dx * dx + dy * dy));
            }
            ranked.sort(Comparator.comparingDouble(Ranked::distance));
            candidates = new ArrayList<>(MAX_ICONS_PER_FRAME);
            for (int i = 0; i < MAX_ICONS_PER_FRAME; i++) {
                candidates.add(ranked.get(i).node());
            }
        }

        for (MasteryNode node : candidates) {
            WeaponEntry entry = node.iconEntryAt(now);
            if (entry == null) {
                continue;
            }
            ItemStack icon = entry.icon();
            ResourceLocation texture = entry.iconTexture();
            if (texture == null && icon.isEmpty()) {
                continue;
            }
            float appear = Mth.clamp(appearOf(node, now), 0.0F, 1.0F);
            float radius = (float) screenRadius(node) * (1.0F + node.hoverAnim * 0.14F);
            float iconRadius = radius * iconScaleFor(node, radius);
            float iconFill = iconFillFor(node, radius);
            float sx = (float) toScreenX(node.graphX);
            float sy = (float) toScreenY(node.graphY);
            if (texture != null) {
                // 方形贴图没有透明通道，整块贴上去是个方框；裁成和节点同形的六边形，比节点小一圈留出金边，再往里裁掉一成边缘
                // 不用先 flush：物品图标那条路每画完一个自己会刷，这里 GuiGraphics 手上没攒东西，白刷等于每帧空转一百多遍
                guiGraphics.pose().pushPose();
                guiGraphics.pose().translate(0.0F, 0.0F, 150.0F);
                RenderUtil.texturedHexagon(guiGraphics.pose().last().pose(), texture,
                        sx, sy, iconRadius * TEXTURE_ICON_RADIUS_FACTOR * iconFill * appear,
                        TEXTURE_ICON_CROP, appear);
                guiGraphics.pose().popPose();
                continue;
            }
            float scale = iconRadius / 16.0F * 1.9F * iconFill * appear;
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(sx - 8.0F * scale, sy - 8.0F * scale, 0.0F);
            guiGraphics.pose().scale(scale, scale, 1.0F);
            guiGraphics.renderItem(icon, 0, 0);
            guiGraphics.pose().popPose();
        }
    }

    // 比 NAME_ZOOM 提前一格：往里滚到显示名字的前一格名字就出来，不用贴得很近才认得出
    // 不同大小的图滚轮倍率不同，所以动态算，不写死
    private double weaponNameZoomThreshold() {
        return Mth.clamp(NAME_ZOOM / zoomStep(), minZoom(), maxZoom());
    }

    private int typeLabelBudget(float scale) {
        if (Double.isInfinite(this.minTypeSpacing)) {
            return 170;
        }
        double room = this.minTypeSpacing * this.zoom - 10.0D;
        return (int) Math.floor(Math.max(0.0D, room) / Math.max(0.1F, scale));
    }

    private boolean typeLabelsVisible(float scale) {
        return this.typeCount > 0 && typeLabelBudget(scale) >= TYPE_LABEL_MIN_BUDGET;
    }

    // 文字跟着板子一起缩放，不用固定屏幕字号：否则缩远后节点只有几像素，字还那么大，整屏全是字
    private void drawNodeOverlays(GuiGraphics guiGraphics, long now) {
        float labelScale = Mth.clamp((float) this.zoom, LABEL_SCALE_MIN, LABEL_SCALE_MAX);
        boolean showLevelDetail = this.zoom >= LEVEL_DETAIL_ZOOM;
        boolean showTypeLabels = typeLabelsVisible(labelScale);
        double weaponNameThreshold = weaponNameZoomThreshold();
        boolean showWeaponNames = this.zoom >= weaponNameThreshold;
        int maxLevel = ClientMasteryCache.snapshot().maxLevel;

        guiGraphics.pose().pushPose();
        // 抬到物品渲染（z=150）之上
        guiGraphics.pose().translate(0.0F, 0.0F, 320.0F);

        // 悬停的那个留到最后画：它的名字放宽了预算，会横着压到邻居头上
        // 按顺序画的话，后面邻居带黑底的等级铭牌会盖掉它名字的后半截
        MasteryNode hoveredNode = this.hovered;
        for (MasteryNode node : this.nodes) {
            if (node == hoveredNode) {
                continue;
            }
            drawNodeOverlay(guiGraphics, node, now, labelScale, showLevelDetail,
                    showTypeLabels, showWeaponNames, maxLevel);
        }
        if (hoveredNode != null) {
            drawNodeOverlay(guiGraphics, hoveredNode, now, labelScale, showLevelDetail,
                    showTypeLabels, showWeaponNames, maxLevel);
        }
        guiGraphics.pose().popPose();
    }


    private void drawNodeOverlay(GuiGraphics guiGraphics, MasteryNode node, long now, float labelScale,
                                 boolean showLevelDetail, boolean showTypeLabels, boolean showWeaponNames,
                                 int maxLevel) {
        if (Mth.clamp(appearOf(node, now), 0.0F, 1.0F) < 0.9F) {
            return;
        }
        // 和六边形、图标用同一个放大系数，不然悬停时节点长大了铭牌原地不动，像被节点吃掉一截
        float radius = (float) screenRadius(node) * (1.0F + node.hoverAnim * 0.14F);
        float sx = (float) toScreenX(node.graphX);
        float sy = (float) toScreenY(node.graphY);
        if (isOffScreen(sx, sy, radius + 46.0F)) {
            return;
        }

        boolean focused = node == this.hovered || node == this.selected;
        // 外圈名字提前一格显示，不能再被 5px 半径门槛二次卡住；低于名字阈值仍保留旧门槛，免得全貌画成一片文字海
        float minLabelRadius = switch (node.type) {
            case SOURCE, INFO, TYPE -> 0.0F;
            case WEAPON -> showWeaponNames ? 0.0F : LABEL_MIN_SCREEN_RADIUS;
        };
        if (radius < minLabelRadius && !focused) {
            return;
        }
        switch (node.type) {
            case INFO -> drawScaledLabel(guiGraphics, node.displayName().getString(),
                    sx, sy - 4.0F * labelScale, labelScale, MasteryPalette.GOLD_BRIGHT, 170);
            case SOURCE -> drawNodeText(guiGraphics, node, sx, sy, radius, labelScale,
                    true, showLevelDetail, maxLevel, MasteryPalette.TEXT);
            // 中圈：铭牌按整圈平均间距统一缩放，名字整圈统一出现 / 隐藏
            // 分支合计那行只在悬停 / 选中时出，免得挤成一团
            case TYPE -> drawNodeText(guiGraphics, node, sx, sy, radius, labelScale,
                    focused || showTypeLabels, showLevelDetail && focused, maxLevel,
                    focused ? MasteryPalette.GOLD_BRIGHT : MasteryPalette.TEXT);
            case WEAPON -> drawNodeText(guiGraphics, node, sx, sy, radius, labelScale,
                    showWeaponNames || focused, showLevelDetail, maxLevel,
                    focused ? MasteryPalette.GOLD_BRIGHT : MasteryPalette.TEXT);
        }
    }

    // 铭牌压住节点边缘，在一堆节点里才看得出哪个数配哪个图标，所以不做成飘在下面的一行字
    private void drawNodeText(GuiGraphics guiGraphics, MasteryNode node, float sx, float sy,
                              float radius, float scale, boolean showName, boolean showDetail,
                              int maxLevel, int nameColor) {
        float below = sy + radius + 3.0F;
        int level = node.hasMastery() ? levelOf(node) : 0;
        boolean focused = node == this.hovered || node == this.selected;

        if (node.hasMastery() && level > 0) {
            String levelText = showDetail ? level + " / " + maxLevel : String.valueOf(level);
            float plaqueScale = levelPlaqueScale(node, scale, focused, levelText);
            if (plaqueScale > 0.0F) {
                below = drawLevelPlaque(guiGraphics, sx, sy, radius, plaqueScale, levelText);
            }
        }
        // 来源 / 类型放大到能看清时，铭牌下补一行分支等级合计：铭牌上是这一层自己的等级，看不出底下几十件武器练成什么样
        if (showDetail && (node.type == MasteryNode.Type.SOURCE || node.type == MasteryNode.Type.TYPE)) {
            Aggregate aggregate = aggregateOf(node, maxLevel);
            if (aggregate != null) {
                float sumScale = scale * SUM_LABEL_SCALE;
                drawScaledLabel(guiGraphics,
                        Component.translatable("gui.albionmastery.node.level_sum",
                                aggregate.levelSum(), aggregate.maxSum()).getString(),
                        sx, below + 1.0F, sumScale, MasteryPalette.TEXT_DIM, 170);
                below += (this.font.lineHeight + 1) * sumScale;
            }
        }
        if (showName) {
            String name = node.displayName().getString();
            int budget = labelBudget(node, scale, focused);
            if (node.type == MasteryNode.Type.SOURCE && !focused && this.font.width(name) > budget) {
                // 来源多了、名字又长（英文）时全貌下内圈挤不下，按词折成两行
                // 折行宽度不小于最长的词（不劈词）、也不小于全名的一半（最多两行）
                int wrapWidth = Math.max(budget, (this.font.width(name) + 1) / 2 + 4);
                for (String word : name.split(" ")) {
                    wrapWidth = Math.max(wrapWidth, this.font.width(word));
                }
                List<String> lines = TextWrap.wrap(this.font, name, wrapWidth);
                drawScaledLabel(guiGraphics, lines.get(0), sx, below + 2.0F, scale, nameColor, 170);
                if (lines.size() > 1) {
                    drawScaledLabel(guiGraphics, String.join(" ", lines.subList(1, lines.size())), sx,
                            below + 2.0F + (this.font.lineHeight + 1) * scale, scale, nameColor, 170);
                }
                return;
            }
            drawScaledLabel(guiGraphics, name, sx, below + 2.0F, scale, nameColor, budget);
        }
    }

    // 来源 / 类型节点挤在一起时，所有牌子按同一个字号往外探会压住旁边的图标，所以按当前圈层可用横向间距收缩，太挤就不画
    // 选中 / 悬停节点和外圈武器节点不做这个限制，免得关键信息也收没了
    private float levelPlaqueScale(MasteryNode node, float scale, boolean focused, String text) {
        if (focused || node.type == MasteryNode.Type.INFO || node.type == MasteryNode.Type.WEAPON) {
            return scale;
        }
        double spacing;
        if (node.type == MasteryNode.Type.SOURCE) {
            double circumference = Math.PI * 2.0D * this.sourceRingRadius * this.zoom;
            spacing = circumference / Math.max(1, this.sourceCount) - 10.0D;
        } else if (node.type == MasteryNode.Type.TYPE) {
            double circumference = Math.PI * 2.0D * this.ringRadii[MasteryNode.Type.TYPE.ordinal()] * this.zoom;
            spacing = circumference / Math.max(1, this.typeCount) - 8.0D;
        } else {
            spacing = node.radius * 2.0D * 1.35D * this.zoom - 6.0D;
        }
        double safeWidth = Math.max(0.0D, spacing);
        double wantedWidth = (this.font.width(text) + 8.0D) * scale;
        if (wantedWidth <= safeWidth) {
            return scale;
        }
        float shrunk = (float) (scale * safeWidth / Math.max(1.0D, wantedWidth));
        // 小到这个程度只剩一条糊掉的金边，不如不画，免得还挡旁边图标
        if (shrunk < 0.46F) {
            return 0.0F;
        }
        return Math.min(scale, shrunk);
    }

    private float drawLevelPlaque(GuiGraphics guiGraphics, float sx, float sy,
                                  float radius, float scale, String text) {
        int textWidth = this.font.width(text);
        int boxWidth = textWidth + 8;
        int boxHeight = 11;

        guiGraphics.pose().pushPose();
        // 铭牌更多地坐在节点内部，少往下探，避免压到相邻节点的图标
        float top = sy + radius - 5.6F * scale;
        guiGraphics.pose().translate(sx, top, 0.0F);
        guiGraphics.pose().scale(scale, scale, 1.0F);

        int left = -boxWidth / 2;
        guiGraphics.fill(left - 1, -1, left + boxWidth + 1, boxHeight + 1, 0xFF0A0806);
        guiGraphics.fill(left, 0, left + boxWidth, boxHeight, MasteryPalette.PANEL_HOVER);
        guiGraphics.fill(left, 0, left + boxWidth, 1, MasteryPalette.GOLD);
        guiGraphics.fill(left, boxHeight - 1, left + boxWidth, boxHeight, MasteryPalette.GOLD_DARK);
        guiGraphics.drawCenteredString(this.font, text, 0, 2, MasteryPalette.GOLD_BRIGHT);

        guiGraphics.pose().popPose();
        return top + (boxHeight + 1) * scale;
    }

    private void drawScaledLabel(GuiGraphics guiGraphics, String text,
                                 float sx, float sy, float scale, int color, int budget) {
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(sx, sy, 0.0F);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        guiGraphics.drawCenteredString(this.font, trimToWidth(text, budget), 0, 0, color);
        guiGraphics.pose().popPose();
    }

    // 外圈相邻节点圆心间距固定（节点直径 × 间距系数），名字超过就会和隔壁糊在一起，所以按实际间距换算预算再截断
    // 文字是缩放绘制的，预算要除回字号缩放才是字体坐标系下的宽度；悬停 / 选中的画在最上层，可以放宽些
    private int labelBudget(MasteryNode node, float scale, boolean focused) {
        if (focused) {
            return 170;
        }
        if (node.type == MasteryNode.Type.INFO) {
            return 170;
        }
        if (node.type == MasteryNode.Type.SOURCE) {
            // 来源装得多时全貌下内圈也挤，放大后自然写全
            // 邻居沿圆周排：顶上、底下的来源，邻居在左右，横向只有一个间距；两侧的来源，邻居在上下，横向宽得多
            double spacing = Math.PI * 2.0D * this.sourceRingRadius * this.zoom / Math.max(1, this.sourceCount);
            double ring = Math.hypot(node.graphX, node.graphY);
            double across = ring <= 0.0D ? 1.0D : Math.abs(node.graphY) / ring;
            double room = spacing / Math.max(0.35D, across) - 6.0D;
            return (int) Mth.clamp(room / Math.max(0.1F, scale), 30.0D, 170.0D);
        }
        if (node.type == MasteryNode.Type.TYPE) {
            return Mth.clamp(typeLabelBudget(scale), 24, 170);
        }
        // 相邻武器的间距，和布局里用的间距系数保持一致
        double spacing = node.radius * 2.0D * 1.35D * this.zoom;
        return (int) Mth.clamp(spacing / Math.max(0.1F, scale), 24.0D, 170.0D);
    }


    private void drawHeader(GuiGraphics guiGraphics) {
        // 抬到物品图标之上：ItemRenderer 内部会把深度推到 150 左右，比普通 fill 高，顶栏画在后面也会被靠近顶边的武器图标盖住
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 600.0F);

        guiGraphics.fill(0, 0, this.width, HEADER_HEIGHT, MasteryPalette.PANEL);
        guiGraphics.fill(0, HEADER_HEIGHT - 1, this.width, HEADER_HEIGHT, MasteryPalette.EDGE);

        int textY = (HEADER_HEIGHT - this.font.lineHeight) / 2 + 1;
        // 搜索框固定占右端这么宽，顶栏的字不许越过它
        int headerLimit = this.width - SEARCH_WIDTH - 16;
        int cursor = 10;
        String title = trimToWidth(this.title.getString(), Math.max(20, headerLimit - 20 - cursor));
        guiGraphics.drawString(this.font, title, cursor, textY,
                MasteryPalette.GOLD_BRIGHT, false);
        cursor += this.font.width(title) + 10;

        double study = this.data.getStudyMultiplier();
        if (Math.abs(study - 1.0D) > 1.0E-6D) {
            // 默认值挂在标题旁边纯属噪音，只在不是 1 倍时才占位置
            Component label = Component.translatable("gui.albionmastery.header.study",
                    formatMultiplier(study));
            cursor = drawHeaderChip(guiGraphics, label, cursor, textY,
                    study > 1.0D ? MasteryPalette.GOLD : MasteryPalette.WARN, headerLimit);
        }

        Progress progress = frameProgress();
        int maxLevel = ClientMasteryCache.snapshot().maxLevel;
        long ceiling = (long) progress.total() * Math.max(1, maxLevel);
        double ratio = ceiling <= 0L ? 0.0D : (double) progress.levelSum() / ceiling;
        drawHeaderChip(guiGraphics, Component.translatable("gui.albionmastery.header.progress",
                progress.levelSum(), ceiling,
                String.format(Locale.ROOT, "%.1f%%", ratio * 100.0D)),
                cursor, textY, MasteryPalette.TEXT, headerLimit);

        // 字号 0.75，够看又不抢地方；看别人时换一句：他的特化只能看不能点
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(10.0F, HEADER_HEIGHT + 4.0F, 0.0F);
        guiGraphics.pose().scale(0.75F, 0.75F, 1.0F);
        guiGraphics.drawString(this.font, Component.translatable(this.viewOnly
                        ? "gui.albionmastery.hint_viewing" : "gui.albionmastery.hint"),
                0, 0, MasteryPalette.TEXT_DIM, false);
        guiGraphics.pose().popPose();

        if (this.sources.isEmpty()) {
            guiGraphics.drawCenteredString(this.font,
                    Component.translatable("gui.albionmastery.no_weapon"),
                    this.width / 2, this.height / 2 - 4, MasteryPalette.TEXT_DIM);
        } else if (!this.viewOnly && !ClientMasteryCache.isSynced()) {
            // 别人的数据是整份拿来的，不存在还没同步
            guiGraphics.drawString(this.font, Component.translatable("gui.albionmastery.not_synced"),
                    10, HEADER_HEIGHT + 14, MasteryPalette.WARN, false);
        }
        guiGraphics.pose().popPose();
    }

    private int drawHeaderChip(GuiGraphics guiGraphics, Component text, int x, int y, int color, int limit) {
        int textX = x + this.font.width("\u00B7") + 6;
        // 放不下就整块不画：顶栏和搜索框都在 z=600，搜索框底色只是半透明，压上去就是两层字叠在一起
        // 排行榜界面也是这么处理的
        if (textX + this.font.width(text) > limit) {
            return x;
        }
        guiGraphics.drawString(this.font, "\u00B7", x, y, MasteryPalette.GOLD_DARK, false);
        guiGraphics.drawString(this.font, text, textX, y, color, false);
        return textX + this.font.width(text) + 10;
    }

    private void drawPanel(GuiGraphics guiGraphics) {
        if (this.selected == null) {
            this.panelScrollable = false;
            this.specButton = null;
            this.adminButtons.clear();
            this.infoTabHits.clear();
            this.panelViewTop = 0;
            this.panelViewBottom = 0;
            return;
        }
        int x = PANEL_PAD;
        int width = PANEL_WIDTH - PANEL_PAD * 2;
        int y = 56;

        if (this.selected != this.panelNode) {
            this.panelNode = this.selected;
            this.panelScroll = 0.0D;
        }

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 400.0F);

        // 底板高度取上一帧实测到的内容底边，比给每种面板硬编码一个高度靠谱：换节点会滞后一帧，肉眼看不出，内容怎么变都不会露到底板外面
        int top = y - PANEL_PAD;
        int bottom = Math.min(this.height - 34, Math.max(y + 40, this.panelBottom + PANEL_PAD));
        this.panelViewTop = top + 1;
        this.panelViewBottom = bottom - 1;
        guiGraphics.fill(0, top, PANEL_WIDTH, bottom, MasteryPalette.PANEL);
        guiGraphics.fill(PANEL_WIDTH - 2, top, PANEL_WIDTH, bottom, MasteryPalette.EDGE);
        guiGraphics.fill(0, top, PANEL_WIDTH, top + 1, MasteryPalette.EDGE);
        guiGraphics.fill(0, bottom - 1, PANEL_WIDTH, bottom, MasteryPalette.EDGE);

        // 内容比一屏还高时（尤其 GUI 缩放调大），超出的部分裁掉用滚轮看，不然字会压在地图上甚至掉到屏幕外面
        int viewport = Math.max(1, bottom - PANEL_PAD - y);
        int content = Math.max(0, this.panelBottom - y);
        double maxScroll = Math.max(0.0D, content - viewport);
        this.panelScroll = Mth.clamp(this.panelScroll, 0.0D, maxScroll);
        this.panelScrollable = maxScroll > 0.0D;

        // 点击区每帧重建：面板内容随等级、解锁状态变化，缓存容易点错
        this.specButton = null;
        this.adminButtons.clear();
        this.infoTabHits.clear();

        // enableScissor 用的是未经 pose 变换的屏幕坐标，要在下面那次 translate 之前调用
        guiGraphics.enableScissor(0, top + 1, PANEL_WIDTH, bottom - 1);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, (float) -this.panelScroll, 0.0F);
        switch (this.selected.type) {
            case INFO -> this.panelBottom = drawInfoPanel(guiGraphics, x, y, width);
            case SOURCE -> this.panelBottom = drawSourcePanel(guiGraphics, x, y, width);
            case TYPE -> this.panelBottom = drawTypePanel(guiGraphics, x, y, width);
            case WEAPON -> this.panelBottom = drawWeaponPanel(guiGraphics, x, y, width);
            default -> {
            }
        }
        if (isAdminView()) {
            this.panelBottom = drawAdminBlock(guiGraphics, this.selected, x, this.panelBottom, width);
        }
        guiGraphics.pose().popPose();
        guiGraphics.disableScissor();

        if (this.panelScrollable) {
            drawPanelScrollbar(guiGraphics, top, bottom, viewport, content);
        }
        guiGraphics.pose().popPose();
    }

    // 没超出就不画：空轨道会让人以为下面还有东西
    private void drawPanelScrollbar(GuiGraphics guiGraphics, int top, int bottom,
                                    int viewport, int content) {
        int trackTop = top + 3;
        int trackBottom = bottom - 3;
        int trackHeight = Math.max(8, trackBottom - trackTop);
        // 滑块长度按可视占内容的比例，最短 12 像素，免得内容很长时缩成一个点
        int thumbHeight = Mth.clamp((int) ((long) trackHeight * viewport / Math.max(1, content)),
                12, trackHeight);
        double maxScroll = Math.max(1.0D, content - viewport);
        int thumbTop = trackTop + (int) Math.round((trackHeight - thumbHeight)
                * Mth.clamp(this.panelScroll / maxScroll, 0.0D, 1.0D));
        int left = PANEL_WIDTH - 6;
        guiGraphics.fill(left, trackTop, left + 2, trackBottom, 0x30000000 | (MasteryPalette.EDGE & 0xFFFFFF));
        guiGraphics.fill(left, thumbTop, left + 2, thumbTop + thumbHeight, MasteryPalette.GOLD);
    }

    private int drawInfoPanel(GuiGraphics guiGraphics, int x, int y, int width) {
        int cursor = drawTitle(guiGraphics, Component.translatable("gui.albionmastery.panel.info_title"),
                null, x, y, width);
        cursor = drawInfoTabs(guiGraphics, x, cursor, width);
        return switch (infoTab) {
            case RULES -> drawInfoRules(guiGraphics, x, cursor, width);
            case HOWTO -> drawInfoHowto(guiGraphics, x, cursor, width);
            default -> drawInfoProgress(guiGraphics, x, cursor, width);
        };
    }

    private int drawInfoTabs(GuiGraphics guiGraphics, int x, int y, int width) {
        this.infoTabHits.clear();
        InfoTab[] tabs = InfoTab.values();
        int height = 14;
        int gap = 2;
        int each = (width - gap * (tabs.length - 1)) / tabs.length;
        int left = x;
        for (int i = 0; i < tabs.length; i++) {
            InfoTab tab = tabs[i];
            // 最后一个补齐余数，三等分除不尽时右边不缺一两个像素
            int right = i == tabs.length - 1 ? x + width : left + each;
            boolean active = tab == infoTab;
            guiGraphics.fill(left, y, right, y + height, active ? 0xFF241B0D : 0x60120E08);
            guiGraphics.fill(left, y + height - 1, right, y + height,
                    active ? MasteryPalette.GOLD : MasteryPalette.EDGE);
            guiGraphics.drawCenteredString(this.font, Component.translatable(tab.key()),
                    (left + right) / 2, y + (height - 8) / 2,
                    active ? MasteryPalette.GOLD_BRIGHT : MasteryPalette.TEXT_DIM);
            this.infoTabHits.add(new InfoTabHit(tab, left, right, y, y + height));
            left = right + gap;
        }
        return y + height + 6;
    }

    private int drawInfoProgress(GuiGraphics guiGraphics, int x, int y, int width) {
        Progress progress = frameProgress();
        int cursor = drawSection(guiGraphics, Component.translatable("gui.albionmastery.panel.info_progress"),
                x, y, width);
        double ratio = progress.total() <= 0 ? 0.0D : (double) progress.unlocked() / progress.total();
        guiGraphics.fill(x - 1, cursor - 1, x + width + 1, cursor + 8, MasteryPalette.EDGE);
        guiGraphics.fill(x, cursor, x + width, cursor + 7, MasteryPalette.TRACK);
        int filled = (int) Math.round(width * Mth.clamp(ratio, 0.0D, 1.0D));
        if (filled > 0) {
            guiGraphics.fill(x, cursor, x + filled, cursor + 7, MasteryPalette.PROGRESS);
        }
        cursor += 12;
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_unlocked"),
                Component.literal(progress.unlocked() + " / " + progress.total()), x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_maxed"),
                Component.literal(String.valueOf(progress.maxed())), x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_level_sum"),
                Component.literal(String.valueOf(progress.levelSum())), x, cursor, width);
        return drawStudyRow(guiGraphics, x, cursor, width);
    }

    private int drawInfoRules(GuiGraphics guiGraphics, int x, int y, int width) {
        MasteryConfig.Snapshot snapshot = ClientMasteryCache.snapshot();
        int cursor = drawSection(guiGraphics, Component.translatable("gui.albionmastery.panel.info_rules"),
                x, y, width);
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_max_level"),
                Component.literal(String.valueOf(snapshot.maxLevel)), x, cursor, width);
        int cap = snapshot.levelCap(ClientMasteryCache.data().getCapStage());
        if (cap < snapshot.maxLevel) {
            cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_level_cap"),
                    Component.literal(String.valueOf(cap)), x, cursor, width);
        }
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_overall"),
                Component.literal(perLevel(snapshot.overallDamagePerLevel)), x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_type"),
                Component.literal(perLevel(snapshot.typeDamagePerLevel)), x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_self"),
                Component.literal(perLevel(snapshot.weaponDamagePerLevel)), x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_cross"),
                Component.literal(perLevel(snapshot.weaponCrossDamagePerLevel)), x, cursor, width) + 8;

        cursor = drawSection(guiGraphics, Component.translatable("gui.albionmastery.panel.info_grind"),
                x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_grind_weapon"),
                Component.literal("\u00D71"), x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_grind_type"),
                Component.literal("\u00D7" + trimNumber(snapshot.typeXpMultiplier)), x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_grind_overall"),
                Component.literal("\u00D7" + trimNumber(snapshot.overallXpMultiplier)), x, cursor, width) + 8;

        cursor = drawSection(guiGraphics, Component.translatable("gui.albionmastery.panel.info_dimension"),
                x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_dim_nether"),
                Component.literal("\u00D7" + trimNumber(snapshot.netherXpMultiplier))
                        .withStyle(ChatFormatting.GOLD), x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_dim_end"),
                Component.literal("\u00D7" + trimNumber(snapshot.endXpMultiplier))
                        .withStyle(ChatFormatting.GOLD), x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_dim_modded"),
                Component.literal("\u00D7" + trimNumber(snapshot.moddedDimensionXpMultiplier))
                        .withStyle(ChatFormatting.GOLD), x, cursor, width) + 8;

        return drawWrapped(guiGraphics, Component.translatable("gui.albionmastery.panel.info_usage"),
                x, cursor, width, MasteryPalette.TEXT_DIM);
    }

    private int drawInfoHowto(GuiGraphics guiGraphics, int x, int y, int width) {
        MasteryConfig.Snapshot snapshot = ClientMasteryCache.snapshot();
        int cursor = y;
        for (int i = 1; i <= 6; i++) {
            Component body = i == 6
                    ? Component.translatable("gui.albionmastery.panel.play_6_d",
                            snapshot.specRules.slot1WeaponPercent, snapshot.specRules.slot2TypePercent)
                    : Component.translatable("gui.albionmastery.panel.play_" + i + "_d");
            cursor = drawHowtoItem(guiGraphics, i,
                    Component.translatable("gui.albionmastery.panel.play_" + i), body, x, cursor, width);
        }
        return cursor - 8;
    }

    private int drawHowtoItem(GuiGraphics guiGraphics, int index, Component title, Component body,
                              int x, int y, int width) {
        int indent = 11;
        guiGraphics.drawString(this.font, Component.literal(String.valueOf(index)),
                x, y, MasteryPalette.GOLD, false);
        guiGraphics.drawString(this.font, title, x + indent, y, MasteryPalette.TEXT, false);
        int cursor = drawWrapped(guiGraphics, body, x + indent, y + LINE + 1,
                width - indent, MasteryPalette.TEXT_DIM);
        return cursor + 8;
    }

    private int drawSourcePanel(GuiGraphics guiGraphics, int x, int y, int width) {
        WeaponSource source = this.selected == null ? null : this.selected.source;
        if (source == null) {
            return y;
        }
        MasteryData data = this.data;
        MasteryConfig.Snapshot snapshot = ClientMasteryCache.snapshot();
        int level = data.getOverallLevel(source.overallKey());
        // 服务端结算时每一层加成都会再乘一道来源倍率（见 MasteryHelper.computeBonus）
        // 面板不乘的话，来源倍率调到 20 倍后这里写的数和实际伤害差 20 倍
        double sourceMultiplier = snapshot.masteryDamageMultiplier(source.id());

        int cursor = drawTitle(guiGraphics, source.displayName(),
                Component.translatable("gui.albionmastery.panel.source_tag"), x, y, width);
        cursor = drawLevelBlock(guiGraphics, x, cursor, width, level,
                data.getOverallXp(source.overallKey()), snapshot.overallCurve(), snapshot.maxLevel) + 8;

        cursor = drawSection(guiGraphics, Component.translatable("gui.albionmastery.panel.section_effect"),
                x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable(bySource("gui.albionmastery.panel.row_grants_all", source.id())),
                Component.literal(formatPercent(level * snapshot.overallDamagePerLevel * sourceMultiplier))
                        .withStyle(ChatFormatting.GOLD), x, cursor, width) + 6;

        // 只有一个类型的来源不画类型节点（比如近战附属），它的等级并到这里显示
        if (source.types().size() == 1) {
            WeaponTypeGroup only = source.types().get(0);
            int typeLevel = data.getTypeLevel(only.key());
            cursor = drawRow(guiGraphics, only.displayName(),
                    Component.literal("Lv." + typeLevel), x, cursor, width);
            cursor = drawRow(guiGraphics, Component.translatable(bySource("gui.albionmastery.panel.row_grants_type", source.id())),
                    Component.literal(formatPercent(typeLevel * snapshot.typeDamagePerLevel
                                    * sourceMultiplier))
                            .withStyle(ChatFormatting.GOLD), x, cursor, width);
        }
        cursor += 6;

        cursor = drawSection(guiGraphics, Component.translatable("gui.albionmastery.panel.section_progress"),
                x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable(bySource("gui.albionmastery.panel.row_type_count", source.id())),
                Component.literal(String.valueOf(source.types().size())), x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable(bySource("gui.albionmastery.panel.row_weapon_count", source.id())),
                Component.literal(String.valueOf(source.weaponCount())), x, cursor, width);

        if (ClientMasteryCache.snapshot().enableSpecialization) {
            cursor = drawSection(guiGraphics, SpecTerms.of(source.id(), "page"), x, cursor + 6, width);
            cursor = drawWrapped(guiGraphics,
                    Component.translatable(bySource("gui.albionmastery.panel.spec_in_type", source.id()),
                            SpecTerms.of(source.id(), "page")),
                    x, cursor, width, MasteryPalette.TEXT_DIM);
        }
        return cursor;
    }

    // 防具不是武器，有 <键>.<来源> 的就用来源自己的说法
    private static String bySource(String key, String sourceId) {
        String specific = key + "." + sourceId;
        return I18n.exists(specific) ? specific : key;
    }

    // 学习倍率直接决定练级速度，被调过之后整行压底色、数值变金，藏在灰字里等于没告诉玩家
    private int drawStudyRow(GuiGraphics guiGraphics, int x, int y, int width) {
        double multiplier = this.data.getStudyMultiplier();
        boolean boosted = Math.abs(multiplier - 1.0D) > 1.0E-6D;
        Component value = Component.literal("\u00D7" + formatMultiplier(multiplier));

        if (boosted) {
            int tint = multiplier > 1.0D ? 0x30E8C25A : 0x30E08A3C;
            guiGraphics.fill(x - 3, y - 2, x + width + 3, y + LINE + 1, tint);
        }
        int valueWidth = this.font.width(value);
        guiGraphics.drawString(this.font,
                Component.translatable("gui.albionmastery.panel.row_study"),
                x, y, MasteryPalette.TEXT_DIM, false);
        guiGraphics.drawString(this.font, value, x + width - valueWidth, y,
                boosted ? MasteryPalette.GOLD_BRIGHT : MasteryPalette.TEXT, false);
        return y + LINE + 2;
    }

    private static String formatMultiplier(double multiplier) {
        if (multiplier == Math.rint(multiplier)) {
            return String.valueOf((long) multiplier);
        }
        return String.format(Locale.ROOT, "%.2f", multiplier)
                .replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    // 完整的特化列表放在 SpecializationScreen：枪械二十几个特化塞进 186 像素宽的面板，找一个要滚好几屏，也看不出装上之后合起来的效果
    private int drawSpecializationBlock(GuiGraphics guiGraphics, String typeKey,
                                        int x, int y, int width) {
        MasteryConfig.Snapshot snapshot = ClientMasteryCache.snapshot();
        if (!snapshot.enableSpecialization) {
            return y;
        }
        MasteryData data = this.data;
        String provider = WeaponKeys.providerOf(typeKey);
        int cursor = drawSection(guiGraphics, Component.translatable("gui.albionmastery.panel.spec_section_type",
                SpecTerms.of(provider, "page")), x, y, width);

        SpecRules rules = snapshot.specRules;
        int opened = 0;
        for (int slot = 1; slot <= rules.slotCount; slot++) {
            if (SpecializationEffects.isSlotUnlocked(data, typeKey, slot, snapshot)) {
                opened++;
            }
        }
        boolean anyUnlocked = opened > 0;
        if (provider != null) {
            cursor = drawWrapped(guiGraphics, Component.translatable("gui.albionmastery.panel.spec_summary",
                    opened, rules.slotCount, SpecTerms.of(provider, "point"),
                    SpecPoints.modPointsAvailable(data, provider, snapshot),
                    SpecPoints.breakthroughPointsAvailable(data, typeKey, snapshot)),
                    x, cursor, width, MasteryPalette.TEXT_DIM) + 2;
        }
        for (int slot = 1; slot <= rules.slotCount; slot++) {
            boolean unlocked = SpecializationEffects.isSlotUnlocked(data, typeKey, slot, snapshot);
            Specialization chosenSpec = Specialization.byKey(data.getSpecialization(typeKey, slot));
            Component value;
            if (!unlocked) {
                value = Component.translatable("gui.albionmastery.panel.spec_slot_locked")
                        .withStyle(ChatFormatting.GRAY);
            } else if (chosenSpec == null || chosenSpec.isStandard()) {
                value = Component.translatable("gui.albionmastery.spec_page.slot_empty")
                        .withStyle(ChatFormatting.GRAY);
            } else {
                int level = SpecializationEffects.levelInSlot(data, typeKey, chosenSpec, slot, rules);
                boolean star = SpecializationEffects.usesBreakthrough(data, typeKey, chosenSpec, slot, rules);
                value = Component.translatable(chosenSpec.nameKey()).append(" " + (star ? "★" : "Lv") + level)
                        .withStyle(level > 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY);
            }
            cursor = drawRow(guiGraphics, SpecTerms.slot(provider, slot), value, x, cursor, width);
        }
        if (!anyUnlocked) {
            cursor = drawSpecLocked(guiGraphics, data, typeKey, snapshot, x, cursor + 2, width);
        } else {
            SpecDescriber.Lines described = SpecDescriber.describe(
                    SpecializationEffects.forData(data, typeKey, snapshot), provider);
            cursor += 2;
            for (Component gain : described.gains()) {
                cursor = drawSpecLine(guiGraphics, "+", gain, MasteryPalette.PROGRESS, x, cursor, width);
            }
            for (Component cost : described.costs()) {
                cursor = drawSpecLine(guiGraphics, "\u2212", cost, MasteryPalette.WARN, x, cursor, width);
            }
        }
        // 外圈的独立配置优先于这里：有单独配过的就提一句，免得玩家改了通用配置发现某把枪没变
        int overrides = SpecializationScreen.countOverrides(data, typeKey);
        if (overrides > 0) {
            cursor = drawWrapped(guiGraphics, Plural.component(bySource("gui.albionmastery.panel.spec_overrides", WeaponKeys.providerOf(typeKey)),
                    overrides, overrides), x, cursor + 3, width, MasteryPalette.TEXT_DIM);
        }
        return drawSpecButton(guiGraphics, typeKey, null, x, cursor + 6, width);
    }

    private int drawSpecButton(GuiGraphics guiGraphics, String typeKey, @Nullable WeaponEntry weapon,
                               int x, int y, int width) {
        int height = 16;
        double contentY = this.mouseYNow + this.panelScroll;
        boolean hover = isInPanel(this.mouseXNow, this.mouseYNow) && this.mouseXNow >= x && this.mouseXNow < x + width
                && contentY >= y && contentY < y + height;
        guiGraphics.fill(x, y, x + width, y + height, hover ? MasteryPalette.withAlpha(MasteryPalette.PANEL_HOVER, 0xF0) : MasteryPalette.withAlpha(MasteryPalette.PANEL, 0xC0));
        int border = hover ? MasteryPalette.GOLD : MasteryPalette.GOLD_DARK;
        guiGraphics.fill(x, y, x + width, y + 1, border);
        guiGraphics.fill(x, y + height - 1, x + width, y + height, border);
        guiGraphics.fill(x, y, x + 1, y + height, border);
        guiGraphics.fill(x + width - 1, y, x + width, y + height, border);
        Component label = Component.translatable(weapon == null
                        ? (this.viewOnly ? "gui.albionmastery.panel.spec_open_view" : "gui.albionmastery.panel.spec_open")
                        : bySource(this.viewOnly ? "gui.albionmastery.panel.spec_open_weapon_view"
                                : "gui.albionmastery.panel.spec_open_weapon", WeaponKeys.providerOf(typeKey)),
                SpecTerms.of(WeaponKeys.providerOf(typeKey), "page"));
        guiGraphics.drawCenteredString(this.font, label, x + width / 2, y + (height - 8) / 2,
                hover ? MasteryPalette.GOLD_BRIGHT : MasteryPalette.TEXT);
        this.specButton = new SpecButton(typeKey, weapon, y, height);
        return y + height;
    }

    // 这里只决定画不画，真正的权限由服务端对每个包重新判
    private boolean isAdminView() {
        LocalPlayer player = Minecraft.getInstance().player;
        return !this.viewOnly && player != null && player.hasPermissions(C2SAdminActionPacket.PERMISSION_LEVEL);
    }

    private int drawAdminBlock(GuiGraphics guiGraphics, MasteryNode node, int x, int y, int width) {
        int cursor = drawSection(guiGraphics, Component.translatable("gui.albionmastery.admin.section")
                .withStyle(style -> style.withColor(MasteryPalette.WARN & 0xFFFFFF)), x, y + 10, width);
        cursor = drawWrapped(guiGraphics, Component.translatable("gui.albionmastery.admin.hint"),
                x, cursor, width, MasteryPalette.TEXT_DIM) + 3;
        C2SAdminActionPacket.Action set = C2SAdminActionPacket.Action.SET_LEVEL;
        C2SAdminActionPacket.Action adjust = C2SAdminActionPacket.Action.ADJUST_LEVEL;
        C2SAdminActionPacket.Action subtree = C2SAdminActionPacket.Action.SET_SUBTREE;
        int step = Screen.hasShiftDown() ? 1 : 10;
        switch (node.type) {
            case INFO -> {
                cursor = drawAdminRow(guiGraphics, x, cursor, width,
                        admin("max_all", "max_all", C2SAdminActionPacket.Action.SET_ALL, "", "", -1, true),
                        admin("wipe_all", "wipe_all", C2SAdminActionPacket.Action.SET_ALL, "", "", 0, true));
                cursor = drawAdminRow(guiGraphics, x, cursor, width,
                        admin("cooldown", "cooldown", C2SAdminActionPacket.Action.CLEAR_COOLDOWN, "", "", 0, false));
            }
            case SOURCE, TYPE -> {
                String key = node.type == MasteryNode.Type.SOURCE ? node.source.overallKey() : node.typeGroup.key();
                String tree = node.type == MasteryNode.Type.SOURCE ? "source" : "type";
                cursor = drawAdminRow(guiGraphics, x, cursor, width,
                        admin("max", "max", set, key, "", -1, false),
                        admin("wipe", "wipe", set, key, "", 0, true),
                        adminStep(-step, adjust, key, ""),
                        adminStep(step, adjust, key, ""));
                cursor = drawAdminRow(guiGraphics, x, cursor, width,
                        admin("max_" + tree, "max_" + tree, subtree, key, "", -1, true),
                        admin("wipe_" + tree, "wipe_" + tree, subtree, key, "", 0, true));
            }
            case WEAPON -> {
                WeaponEntry weapon = node.weapon;
                cursor = drawAdminRow(guiGraphics, x, cursor, width,
                        admin("max", "max", set, weapon.key(), weapon.typeKey(), -1, false),
                        admin("wipe", "wipe", set, weapon.key(), weapon.typeKey(), 0, true),
                        adminStep(-step, adjust, weapon.key(), weapon.typeKey()),
                        adminStep(step, adjust, weapon.key(), weapon.typeKey()));
                String giveKey = "gui.albionmastery.admin.give." + WeaponKeys.providerOf(weapon.key());
                cursor = drawAdminRow(guiGraphics, x, cursor, width,
                        new AdminAction("give", Component.translatable(I18n.exists(giveKey)
                                ? giveKey : "gui.albionmastery.admin.give.default"),
                                C2SAdminActionPacket.Action.GIVE_WEAPON, weapon.key(), weapon.typeKey(), 0, false));
            }
            default -> {
            }
        }
        return cursor;
    }

    // 二次确认认的是哪个节点上的哪个按钮：只记按钮的话，在 A 类型上点一下、换到 B 类型再点，B 会被直接清零
    private static String armKey(AdminAction action) {
        return action.id() + "|" + action.key();
    }

    private static AdminAction admin(String id, String labelKey, C2SAdminActionPacket.Action action, String key,
                                     String typeKey, int value, boolean confirm) {
        return new AdminAction(id, Component.translatable("gui.albionmastery.admin." + labelKey), action, key,
                typeKey, value, confirm);
    }

    private static AdminAction adminStep(int delta, C2SAdminActionPacket.Action action, String key, String typeKey) {
        return new AdminAction(delta < 0 ? "minus" : "plus",
                Component.literal((delta < 0 ? "\u2212" : "+") + Math.abs(delta)), action, key, typeKey, delta, false);
    }

    private int drawAdminRow(GuiGraphics guiGraphics, int x, int y, int width, AdminAction... actions) {
        int gap = 3;
        int height = 14;
        int buttonWidth = (width - gap * (actions.length - 1)) / actions.length;
        double contentY = this.mouseYNow + this.panelScroll;
        long now = Util.getMillis();
        for (int i = 0; i < actions.length; i++) {
            AdminAction action = actions[i];
            int left = x + i * (buttonWidth + gap);
            int right = i == actions.length - 1 ? x + width : left + buttonWidth;
            boolean hover = isInPanel(this.mouseXNow, this.mouseYNow) && this.mouseXNow >= left && this.mouseXNow < right
                    && contentY >= y && contentY < y + height;
            boolean armed = armKey(action).equals(this.armedAdmin) && now < this.armedUntilMs;
            guiGraphics.fill(left, y, right, y + height, armed ? 0x60E08A3C : hover ? MasteryPalette.withAlpha(MasteryPalette.PANEL_HOVER, 0xF0) : MasteryPalette.withAlpha(MasteryPalette.PANEL, 0xC0));
            int border = armed || (action.confirm() && hover) ? MasteryPalette.WARN
                    : hover ? MasteryPalette.GOLD : MasteryPalette.GOLD_DARK;
            guiGraphics.fill(left, y, right, y + 1, border);
            guiGraphics.fill(left, y + height - 1, right, y + height, border);
            guiGraphics.fill(left, y, left + 1, y + height, border);
            guiGraphics.fill(right - 1, y, right, y + height, border);
            Component label = armed ? Component.translatable("gui.albionmastery.admin.confirm") : action.label();
            String text = this.font.plainSubstrByWidth(label.getString(), right - left - 4);
            guiGraphics.drawCenteredString(this.font, text, (left + right) / 2, y + (height - 8) / 2,
                    armed ? MasteryPalette.GOLD_WHITE : hover ? MasteryPalette.GOLD_BRIGHT : MasteryPalette.TEXT);
            this.adminButtons.add(new AdminButton(action, left, right, y, height));
        }
        return y + height + 3;
    }

    private boolean clickAdmin(double mouseX, double contentY) {
        for (AdminButton button : this.adminButtons) {
            if (mouseX < button.left() || mouseX >= button.right()
                    || contentY < button.top() || contentY >= button.top() + button.height()) {
                continue;
            }
            AdminAction action = button.action();
            long now = Util.getMillis();
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            if (action.confirm() && !(armKey(action).equals(this.armedAdmin) && now < this.armedUntilMs)) {
                this.armedAdmin = armKey(action);
                this.armedUntilMs = now + 3000L;
                return true;
            }
            this.armedAdmin = null;
            NetworkHandler.sendToServer(new C2SAdminActionPacket(action.action(), action.key(), action.typeKey(),
                    action.value()));
            return true;
        }
        return false;
    }

    // 不只写一行「满级后解锁」：玩家真正想知道的是还差多少
    private int drawSpecLocked(GuiGraphics guiGraphics, MasteryData data, String typeKey,
                               MasteryConfig.Snapshot snapshot, int x, int y, int width) {
        String providerId = WeaponKeys.providerOf(typeKey);
        int gate = SpecializationEffects.weaponGate(data, typeKey, snapshot);
        int best = 0;
        for (MasteryData.WeaponRecord record : data.getWeaponsView().values()) {
            if (typeKey.equals(record.typeKey)) {
                best = Math.max(best, record.level);
            }
        }
        int cursor = drawWrapped(guiGraphics,
                Component.translatable(bySource("gui.albionmastery.panel.spec_locked", providerId), SpecTerms.slot(providerId, 1)),
                x, y, width, MasteryPalette.TEXT_DIM) + 2;
        // 槽 1 只看武器门槛：这个类型里练得最高的那把到没到；类型练满也行，另画一根条
        cursor = drawSpecRequirement(guiGraphics, bySource("gui.albionmastery.panel.spec_need_weapon", providerId),
                best, gate, x, cursor, width);
        int bypass = SpecRules.levelOf(snapshot.specRules.typeBypassPercent, snapshot.maxLevel);
        if (bypass <= 0) {
            return cursor;
        }
        return drawSpecRequirement(guiGraphics, bySource("gui.albionmastery.panel.spec_need_type_bypass", providerId),
                data.getTypeLevel(typeKey), bypass, x, cursor, width);
    }

    private int drawSpecRequirement(GuiGraphics guiGraphics, String labelKey, int level, int max,
                                    int x, int y, int width) {
        boolean done = level >= max;
        int cursor = drawRow(guiGraphics, Component.translatable(labelKey),
                Component.literal(level + " / " + max)
                        .withStyle(done ? ChatFormatting.GREEN : ChatFormatting.GRAY),
                x, y, width);
        guiGraphics.fill(x, cursor, x + width, cursor + 4, MasteryPalette.TRACK);
        int filled = (int) Math.round(width * Mth.clamp((double) level / max, 0.0D, 1.0D));
        if (filled > 0) {
            guiGraphics.fill(x, cursor, x + filled, cursor + 4,
                    done ? MasteryPalette.GOLD_BRIGHT : MasteryPalette.PROGRESS);
        }
        return cursor + 8;
    }

    // 符号单独画、说明整体缩进，换行后第二行和第一行文字的左边缘对齐，不会顶到符号下面
    private int drawSpecLine(GuiGraphics guiGraphics, String bullet, Component text,
                             int bulletColor, int x, int y, int width) {
        guiGraphics.drawString(this.font, bullet, x, y, bulletColor, false);
        return drawWrapped(guiGraphics, text, x + SPEC_BULLET_WIDTH, y,
                width - SPEC_BULLET_WIDTH, MasteryPalette.TEXT_DIM);
    }

    private int drawTypePanel(GuiGraphics guiGraphics, int x, int y, int width) {
        WeaponTypeGroup group = this.selected == null ? null : this.selected.typeGroup;
        if (group == null) {
            return y;
        }
        MasteryData data = this.data;
        MasteryConfig.Snapshot snapshot = ClientMasteryCache.snapshot();
        int level = data.getTypeLevel(group.key());
        // 同上：这一层加成在结算时也要乘来源倍率
        double sourceMultiplier = snapshot.masteryDamageMultiplier(WeaponKeys.providerOf(group.key()));

        int cursor = drawTitle(guiGraphics, group.displayName(),
                Component.translatable(bySource("gui.albionmastery.panel.type_tag", WeaponKeys.providerOf(group.key()))), x, y, width);
        cursor = drawLevelBlock(guiGraphics, x, cursor, width, level,
                data.getTypeXp(group.key()), snapshot.typeCurve(), snapshot.maxLevel) + 8;

        cursor = drawSection(guiGraphics, Component.translatable("gui.albionmastery.panel.section_effect"),
                x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable(bySource("gui.albionmastery.panel.row_grants_type", WeaponKeys.providerOf(group.key()))),
                Component.literal(formatPercent(level * snapshot.typeDamagePerLevel * sourceMultiplier))
                        .withStyle(ChatFormatting.GOLD), x, cursor, width);

        int unlocked = 0;
        int totalLevels = 0;
        for (WeaponEntry entry : group.weapons()) {
            int weaponLevel = data.getWeaponLevel(entry.key());
            if (weaponLevel > 0) {
                unlocked++;
            }
            totalLevels += weaponLevel;
        }
        cursor += 6;
        cursor = drawSection(guiGraphics, Component.translatable("gui.albionmastery.panel.section_progress"),
                x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable(bySource("gui.albionmastery.panel.row_unlocked", WeaponKeys.providerOf(group.key()))),
                Component.literal(unlocked + " / " + group.weapons().size()), x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_pool"),
                Component.literal(totalLevels + "  "
                        + formatPercent(totalLevels * snapshot.weaponCrossDamagePerLevel
                                * sourceMultiplier)),
                x, cursor, width);

        // 特化挂在类型这一层：同样是枪，步枪和霰弹枪该走的路子完全不同
        return drawSpecializationBlock(guiGraphics, group.key(), x, cursor + 6, width);
    }

    // 只有 TACZ 和近战附属是真的按枪包 / 刀包分的，拔刀剑、法术、原版武器的命名空间就是出它的模组，叫「枪包」不对
    private static Component packLabel(WeaponEntry weapon) {
        String specific = "gui.albionmastery.panel.row_pack." + WeaponKeys.providerOf(weapon.key());
        return Component.translatable(I18n.exists(specific) ? specific : "gui.albionmastery.panel.row_pack");
    }

    private static Component packValue(WeaponEntry weapon) {
        String namespace = weapon.packNamespace();
        return Component.literal(Platform.get().modDisplayName(namespace)
                .filter(name -> !name.isBlank())
                .orElse(namespace));
    }

    private int drawWeaponPanel(GuiGraphics guiGraphics, int x, int y, int width) {
        WeaponEntry weapon = this.selected == null ? null : this.selected.weapon;
        if (weapon == null) {
            return y;
        }
        MasteryData data = this.data;
        MasteryConfig.Snapshot snapshot = ClientMasteryCache.snapshot();
        int level = data.getWeaponLevel(weapon.key());

        ResolvedWeapon resolved = new ResolvedWeapon(
                weapon.overallKey(), weapon.weaponId(), weapon.type(),
                weapon.key(), weapon.typeKey(), weapon.overallKey());
        MasteryHelper.Bonus bonus = MasteryHelper.computeBonus(data, resolved, snapshot);

        int cursor = drawTitle(guiGraphics, weapon.displayName(),
                ClientWeaponRegistry.typeName(weapon.typeKey()), x, y, width);
        cursor = drawRow(guiGraphics, packLabel(weapon), packValue(weapon), x, cursor, width) + 6;

        cursor = drawLevelBlock(guiGraphics, x, cursor, width, level,
                data.getWeaponXp(weapon.key()), snapshot.weaponCurve(), snapshot.maxLevel) + 10;

        cursor = drawSection(guiGraphics, Component.translatable(bySource("gui.albionmastery.panel.section_bonus", WeaponKeys.providerOf(weapon.typeKey()))),
                x, cursor, width);
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_total"),
                Component.literal(formatPercent(bonus.total())).withStyle(ChatFormatting.GOLD),
                x, cursor, width);
        // 特化的伤害倍率不算在「专精加成」里，单独一行，再给一行两者相乘的最终倍率
        // 重型弹药那 3 倍不在这里显示的话，玩家会以为没生效
        SpecializationValues specValues = SpecializationEffects.forData(data, resolved, snapshot);
        if (specValues.damage() != 1.0D) {
            cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_spec_damage",
                            SpecTerms.of(WeaponKeys.providerOf(weapon.typeKey()), "spec")),
                    Component.literal("\u00d7" + formatMultiplier(specValues.damage())).withStyle(ChatFormatting.GOLD),
                    x, cursor, width);
            cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_final_damage",
                            SpecTerms.of(WeaponKeys.providerOf(weapon.typeKey()), "spec")),
                    Component.literal("\u00d7" + formatMultiplier(bonus.multiplier() * specValues.damage()))
                            .withStyle(ChatFormatting.GOLD),
                    x, cursor, width);
        }
        if (bonus.capped()) {
            cursor = drawWrapped(guiGraphics, Component.translatable("gui.albionmastery.panel.capped"),
                    x, cursor, width, MasteryPalette.WARN);
        }
        cursor += 4;
        cursor = drawRow(guiGraphics,
                Component.translatable("gui.albionmastery.panel.row_from_overall", bonus.overallLevel()),
                Component.literal(formatPercent(bonus.fromOverall())), x, cursor, width);
        cursor = drawRow(guiGraphics,
                Component.translatable("gui.albionmastery.panel.row_from_type", bonus.typeLevel()),
                Component.literal(formatPercent(bonus.fromType())), x, cursor, width);
        cursor = drawRow(guiGraphics,
                Component.translatable(bySource("gui.albionmastery.panel.row_from_self", WeaponKeys.providerOf(weapon.typeKey())), bonus.weaponLevel()),
                Component.literal(formatPercent(bonus.fromSelf())), x, cursor, width);
        cursor = drawRow(guiGraphics,
                Component.translatable("gui.albionmastery.panel.row_from_others", bonus.typeLevelSum()),
                Component.literal(formatPercent(bonus.fromOthers())), x, cursor, width) + 8;

        cursor = drawRow(guiGraphics, Component.translatable(bySource("gui.albionmastery.panel.row_contribution", WeaponKeys.providerOf(weapon.typeKey()))),
                Component.literal(formatPercent(level * snapshot.weaponCrossDamagePerLevel
                        * snapshot.masteryDamageMultiplier(WeaponKeys.providerOf(weapon.typeKey())))),
                x, cursor, width);

        cursor = drawSpecEffects(guiGraphics, weapon.typeKey(), weapon.key(), data, snapshot, x, cursor + 6, width);
        if (snapshot.enableSpecialization) {
            // 按 B 对着武器打开时选中的是武器节点，从这里直接进这件武器自己的特化页面
            cursor = drawSpecButton(guiGraphics, weapon.typeKey(), weapon, x, cursor + 6, width);
        }
        return cursor;
    }

    // 只列真正变了的几项：一个特化通常只动两三个维度，几十项全列、大半写着 ×1，等于让人自己找重点
    // 列的是两个槽叠加后的实际数值，文本由 SpecDescriber 按数值生成，和特化卡片上的说法一致
    private int drawSpecEffects(GuiGraphics guiGraphics, String typeKey, @Nullable String weaponKey,
                                MasteryData data, MasteryConfig.Snapshot snapshot, int x, int y, int width) {
        if (!snapshot.enableSpecialization) {
            return y;
        }
        String provider = WeaponKeys.providerOf(typeKey);
        // 先说清楚这件武器用的是哪一份：单独配置（外圈）优先，没有就跟随类型的通用配置（中圈）
        int cursor = drawSection(guiGraphics, SpecTerms.of(provider, "page"), x, y, width);
        boolean own = data.hasWeaponOverride(weaponKey);
        cursor = drawWrapped(guiGraphics, Component.translatable(own
                        ? "gui.albionmastery.panel.spec_mode_own" : "gui.albionmastery.panel.spec_mode_follow",
                ClientWeaponRegistry.typeName(typeKey)), x, cursor, width,
                own ? MasteryPalette.GOLD : MasteryPalette.TEXT_DIM) + 2;
        if (weaponKey != null && !SpecializationEffects.weaponPassesGate(data, typeKey, weaponKey, snapshot)) {
            return drawWrapped(guiGraphics, Component.translatable(bySource("gui.albionmastery.panel.spec_weapon_gate", provider),
                    data.getWeaponLevel(weaponKey), SpecializationEffects.weaponGate(data, typeKey, snapshot)),
                    x, cursor, width, MasteryPalette.WARN);
        }
        // 几个槽都生效时名字都列出来，否则玩家看不出叠加的特化在不在起作用
        List<Specialization> active = new ArrayList<>(WeaponKeys.SPEC_SLOTS);
        List<Integer> activeSlots = new ArrayList<>(WeaponKeys.SPEC_SLOTS);
        for (int slot = 1; slot <= snapshot.specRules.slotCount; slot++) {
            Specialization spec = SpecializationEffects.activeSpec(data, typeKey, weaponKey, slot, snapshot);
            // 和前面任一槽同系（或同一个）的不生效（规则见 SpecializationEffects.forData），这里也不列
            boolean clash = false;
            for (Specialization other : active) {
                if (other == spec || (spec != null && spec.conflictsWith(other))) {
                    clash = true;
                    break;
                }
            }
            if (spec != null && !clash) {
                active.add(spec);
                activeSlots.add(slot);
            }
        }
        if (active.isEmpty()) {
            return cursor;
        }
        SpecializationValues values = SpecializationEffects.forData(data, typeKey, weaponKey, snapshot);

        for (int i = 0; i < active.size(); i++) {
            Specialization spec = active.get(i);
            int slot = activeSlots.get(i);
            boolean star = SpecializationEffects.usesBreakthrough(data, typeKey, spec, slot, snapshot.specRules);
            int level = SpecializationEffects.levelInSlot(data, typeKey, spec, slot, snapshot.specRules);
            cursor = drawRow(guiGraphics, Component.translatable(spec.nameKey()),
                    Component.literal((star ? "★" : "Lv") + level).withStyle(ChatFormatting.GOLD), x, cursor, width);
        }

        SpecDescriber.Lines described = SpecDescriber.describe(values, provider);
        for (Component gain : described.gains()) {
            cursor = drawSpecLine(guiGraphics, "+", gain, MasteryPalette.PROGRESS, x, cursor, width);
        }
        for (Component cost : described.costs()) {
            cursor = drawSpecLine(guiGraphics, "\u2212", cost, MasteryPalette.WARN, x, cursor, width);
        }
        return cursor;
    }

    private int drawTitle(GuiGraphics guiGraphics, Component title, @Nullable Component subtitle,
                          int x, int y, int width) {
        int cursor = drawWrapped(guiGraphics, title, x, y, width, MasteryPalette.GOLD_BRIGHT);
        if (subtitle != null) {
            cursor = drawWrapped(guiGraphics, subtitle, x, cursor + 1, width, MasteryPalette.TEXT_DIM);
        }
        guiGraphics.fill(x, cursor + 4, x + width, cursor + 5, MasteryPalette.EDGE);
        return cursor + 11;
    }

    private int drawSection(GuiGraphics guiGraphics, Component title, int x, int y, int width) {
        guiGraphics.drawString(this.font, title, x, y, MasteryPalette.GOLD, false);
        guiGraphics.fill(x, y + LINE, x + width, y + LINE + 1, 0x406B5223);
        return y + LINE + 5;
    }

    // 数值不直接塞进句子：中文换行会把「每 1」和「级」拆到两行，所以做成左标签、右对齐数值两栏
    private int drawRow(GuiGraphics guiGraphics, Component label, Component value,
                        int x, int y, int width) {
        int valueWidth = this.font.width(value);
        int labelMax = Math.max(20, width - valueWidth - 8);
        guiGraphics.drawString(this.font, trimToWidth(label.getString(), labelMax),
                x, y, MasteryPalette.TEXT_DIM, false);
        guiGraphics.drawString(this.font, value, x + width - valueWidth, y, MasteryPalette.TEXT, false);
        return y + LINE + 2;
    }

    private int drawLevelBlock(GuiGraphics guiGraphics, int x, int y, int width,
                               int level, long xp, LevelCurve curve, int maxLevel) {
        String levelText = "Lv." + level;
        String maxText = "/ " + maxLevel;
        guiGraphics.drawString(this.font, levelText, x, y, MasteryPalette.GOLD_BRIGHT, false);
        guiGraphics.drawString(this.font, maxText, x + this.font.width(levelText) + 4, y,
                MasteryPalette.TEXT_DIM, false);
        int cursor = y + LINE + 3;

        long inLevel = curve.xpInCurrentLevel(xp);
        long span = curve.xpForCurrentLevelSpan(xp);
        double ratio = span > 0L ? (double) inLevel / (double) span : 1.0D;

        guiGraphics.fill(x - 1, cursor - 1, x + width + 1, cursor + 8, MasteryPalette.EDGE);
        guiGraphics.fill(x, cursor, x + width, cursor + 7, MasteryPalette.TRACK);
        int filled = (int) Math.round(width * Mth.clamp(ratio, 0.0D, 1.0D));
        if (filled > 0) {
            guiGraphics.fill(x, cursor, x + filled, cursor + 7, MasteryPalette.PROGRESS);
        }
        cursor += 12;

        if (level >= maxLevel) {
            guiGraphics.drawString(this.font, Component.translatable("gui.albionmastery.panel.maxed"),
                    x, cursor, MasteryPalette.GOLD_BRIGHT, false);
            return cursor + LINE;
        }
        cursor = drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_level_xp"),
                Component.literal(inLevel + " / " + span), x, cursor, width);
        return drawRow(guiGraphics, Component.translatable("gui.albionmastery.panel.row_to_next"),
                Component.literal(String.valueOf(curve.xpRemainingToNextLevel(xp))), x, cursor, width);
    }

    private int drawWrapped(GuiGraphics guiGraphics, Component text, int x, int y, int width, int color) {
        int cursor = y;
        // 用自己那套折行（TextWrap）：原版的折法会把逗号句号甩到行首，整页看下来很累
        for (String line : TextWrap.wrap(this.font, text.getString(), width)) {
            guiGraphics.drawString(this.font, line, x, cursor, color, false);
            cursor += LINE;
        }
        return cursor;
    }

    private void drawHoverTooltip(GuiGraphics guiGraphics, MasteryNode node, int mouseX, int mouseY) {
        MasteryConfig.Snapshot snapshot = ClientMasteryCache.snapshot();
        List<Component> lines = new ArrayList<>();
        lines.add(node.displayName());
        int level = node.hasMastery() ? levelOf(node) : -1;
        if (level >= 0) {
            lines.add(Component.translatable("gui.albionmastery.tooltip.level", level,
                    snapshot.maxLevel));
        }
        if (node.type == MasteryNode.Type.WEAPON && node.weapon != null && snapshot.enableSpecialization
                && this.data.hasWeaponOverride(node.weapon.key())) {
            lines.add(Component.translatable("gui.albionmastery.tooltip.spec_own",
                    SpecTerms.of(WeaponKeys.providerOf(node.weapon.key()), "page")).withStyle(ChatFormatting.GOLD));
        }

        // 不用 renderComponentTooltip：原版那圈紫边渐变和这套金褐配色不搭，自己画一个和详情面板同款的小卡片
        int width = 0;
        for (Component line : lines) {
            width = Math.max(width, this.font.width(line));
        }
        // 高度按文字实际占的行高加上下等量内边距：LINE 比字高多出的行距若全堆在底部，看起来就是字贴着上边、底下空一截
        int textHeight = lines.size() * LINE - (LINE - this.font.lineHeight);
        boolean bar = level > 0;
        int height = textHeight + TOOLTIP_PAD_Y * 2 + (bar ? BAR_HEIGHT + 3 : 0);

        int x = mouseX + 12;
        int y = mouseY - 6;
        if (x + width + 10 > this.width) {
            x = mouseX - width - 14;
        }
        if (y + height > this.height) {
            y = this.height - height - 2;
        }
        y = Math.max(2, y);

        int left = x - TOOLTIP_PAD_X;
        int right = x + width + TOOLTIP_PAD_X;
        int top = y;
        int bottom = y + height;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 600.0F);
        guiGraphics.fill(left, top, right, bottom, MasteryPalette.PANEL);
        guiGraphics.fill(left, top, right, top + 1, MasteryPalette.EDGE);
        guiGraphics.fill(left, bottom - 1, right, bottom, MasteryPalette.EDGE);
        guiGraphics.fill(left, top, left + 1, bottom, MasteryPalette.GOLD_DARK);
        guiGraphics.fill(right - 1, top, right, bottom, MasteryPalette.GOLD_DARK);

        int cursor = y + TOOLTIP_PAD_Y;
        guiGraphics.drawString(this.font, lines.get(0), x, cursor, MasteryPalette.GOLD_BRIGHT, false);
        cursor += LINE;
        for (int i = 1; i < lines.size(); i++) {
            guiGraphics.drawString(this.font, lines.get(i), x, cursor, MasteryPalette.TEXT_DIM, false);
            cursor += LINE;
        }
        if (bar) {
            double ratio = Mth.clamp((double) level / Math.max(1, snapshot.maxLevel), 0.0D, 1.0D);
            int barTop = bottom - TOOLTIP_PAD_Y - BAR_HEIGHT;
            guiGraphics.fill(x, barTop, x + width, barTop + BAR_HEIGHT, MasteryPalette.TRACK);
            guiGraphics.fill(x, barTop, x + (int) Math.round(width * ratio), barTop + BAR_HEIGHT,
                    ratio >= 1.0D ? MasteryPalette.GOLD_BRIGHT : MasteryPalette.PROGRESS);
        }
        guiGraphics.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.scaleKnob.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != 0) {
            return false;
        }
        if (isOnButton(mouseX, mouseY)) {
            resetView();
            return true;
        }
        if (isOnSecondButton(mouseX, mouseY)) {
            clickSecondButton();
            return true;
        }
        if (isOnRankBadge(mouseX, mouseY)) {
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            Minecraft.getInstance().setScreen(new RankTrackScreen(this.data, this.owner, this));
            return true;
        }
        if (this.searchBox != null && mouseY < HEADER_HEIGHT) {
            // 顶栏整条都不参与地图操作，免得点标题就把镜头拖跑了
            return this.searchBox.mouseClicked(mouseX, mouseY, button);
        }
        if (this.searchBox != null && this.searchBox.isFocused()) {
            this.searchBox.setFocused(false);
            setFocused(null);
        }
        if (isInPanel(mouseX, mouseY)) {
            return clickPanel(mouseX, mouseY);
        }

        MasteryNode node = pickNode(mouseX, mouseY);
        if (node != null) {
            long now = Util.getMillis();
            boolean doubleClick = node == this.lastClickedNode && now - this.lastClickMs < DOUBLE_CLICK_MS;
            this.lastClickedNode = node;
            this.lastClickMs = now;
            if (doubleClick) {
                this.selected = node;
                updatePath();
                flyTo(node);
                return true;
            }
            this.selected = node == this.selected ? null : node;
            updatePath();
            return true;
        }
        this.lastClickedNode = null;

        this.selected = null;
        updatePath();
        this.dragging = true;
        this.flying = false;
        this.hasZoomAnchor = false;
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.scaleKnob.mouseReleased(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0) {
            this.dragging = false;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.dragging && button == 0) {
            this.flying = false;
            // 拖动直接改当前值，不做插值，否则手感发飘
            this.hasZoomAnchor = false;
            this.panX += mouseX - this.lastMouseX;
            this.panY += mouseY - this.lastMouseY;
            this.lastMouseX = mouseX;
            this.lastMouseY = mouseY;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double delta) {
        if (this.scaleKnob.contains(mouseX, mouseY)) {
            return true;
        }
        if (isInPanel(mouseX, mouseY) && this.panelScrollable) {
            this.panelScroll = Math.max(0.0D, this.panelScroll - delta * PANEL_SCROLL_STEP);
            return true;
        }
        this.flying = false;
        double step = zoomStep();
        double newZoom = Mth.clamp(this.targetZoom * (delta > 0.0D ? step : 1.0D / step),
                minZoom(), maxZoom());
        if (Math.abs(newZoom - this.targetZoom) < 1.0E-6D) {
            return true;
        }
        // 只在没有进行中的缩放时重新取锚点：连续滚轮沿用同一个锚点，视角才会稳稳往那个点推进，不会每滚一格换个参照点、越滚越偏
        if (!this.hasZoomAnchor) {
            this.anchorScreenX = mouseX;
            this.anchorScreenY = mouseY;
            this.anchorGraphX = (mouseX - baseX() - this.panX) / this.zoom;
            this.anchorGraphY = (mouseY - baseY() - this.panY) / this.zoom;
            this.hasZoomAnchor = true;
        }
        this.targetZoom = newZoom;
        return true;
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (this.searchBox != null && this.searchBox.isFocused()) {
            return this.searchBox.charTyped(codePoint, modifiers);
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.scaleKnob.keyPressed(keyCode)) {
            return true;
        }
        // 搜索框有焦点时，除 ESC 外的按键先给它，不然打字打到 b 就把界面关了
        if (this.searchBox != null && this.searchBox.isFocused()
                && keyCode != org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER
                    || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
                jumpToFirstHit();
                return true;
            }
            this.searchBox.keyPressed(keyCode, scanCode, modifiers);
            // 不管 EditBox 认不认这个键都吞掉：字母键它返回 false（字符走 charTyped），放下去会匹配到打开界面的 B 键
            // 打拼音 bu、ba 时一按 b 界面就关了
            return true;
        }
        if (KeyBindings.OPEN_MASTERY.matches(keyCode, scanCode)) {
            // 按开界面那个键是「我不看了」：看别人时也整叠关掉，不回排行榜
            Minecraft.getInstance().setScreen(null);
            return true;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE
                && this.searchBox != null && this.searchBox.isFocused()) {
            this.searchBox.setFocused(false);
            return true;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE && this.selected != null) {
            this.selected = null;
            updatePath();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private boolean isInPanel(double mouseX, double mouseY) {
        // 面板只占左边一截高度，上下露出来的仍是地图：只判 X 的话那两块地图点不动、拖不动、滚轮也不缩放
        return this.selected != null && mouseX <= PANEL_WIDTH
                && mouseY >= this.panelViewTop - 1 && mouseY <= this.panelViewBottom;
    }

    private boolean clickPanel(double mouseX, double mouseY) {
        // 面板滚动时，超出可视区的按钮虽然被裁掉了，点击区还在；不先挡住的话，点面板下方的空白处会触发看不见的「全部满级」
        if (mouseY < this.panelViewTop || mouseY >= this.panelViewBottom) {
            return false;
        }
        double contentY = mouseY + this.panelScroll;
        for (InfoTabHit hit : this.infoTabHits) {
            if (mouseX >= hit.left() && mouseX < hit.right()
                    && contentY >= hit.top() && contentY < hit.bottom()) {
                if (infoTab != hit.tab()) {
                    infoTab = hit.tab();
                    this.panelScroll = 0.0D;
                }
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
        }
        if (clickAdmin(mouseX, contentY)) {
            return true;
        }
        SpecButton button = this.specButton;
        if (button == null) {
            return false;
        }
        if (contentY < button.top() || contentY >= button.top() + button.height()) {
            return false;
        }
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        WeaponEntry weapon = button.weapon();
        Minecraft.getInstance().setScreen(new SpecializationScreen(this.data, button.typeKey(),
                ClientWeaponRegistry.typeName(button.typeKey()),
                weapon == null ? null : weapon.key(), weapon == null ? null : weapon.displayName(),
                this, this.viewOnly));
        return true;
    }

    @Nullable
    private MasteryNode pickNode(double mouseX, double mouseY) {
        // 面板、顶栏、左下两个按钮、右上段位徽章底下的节点不算：不然鼠标停在按钮上，底下节点的悬停提示会盖住按钮
        if (isInPanel(mouseX, mouseY) || mouseY < HEADER_HEIGHT
                || isOnButton(mouseX, mouseY) || isOnSecondButton(mouseX, mouseY)
                || isOnRankBadge(mouseX, mouseY) || this.scaleKnob.contains(mouseX, mouseY)) {
            return null;
        }
        for (int i = this.nodes.size() - 1; i >= 0; i--) {
            MasteryNode node = this.nodes.get(i);
            double radius = screenRadius(node);
            double dx = mouseX - toScreenX(node.graphX);
            double dy = mouseY - toScreenY(node.graphY);
            if (dx * dx + dy * dy <= radius * radius) {
                return node;
            }
        }
        return null;
    }

    // 只做最粗的一步：两个端点同时在屏幕某一侧之外，整条线一定看不见
    // 斜穿屏幕角落的少数线照常画，要的是便宜且绝不误杀，不是精确
    private boolean isSegmentOffScreen(float x1, float y1, float x2, float y2) {
        float margin = 8.0F;
        return (x1 < -margin && x2 < -margin)
                || (x1 > this.width + margin && x2 > this.width + margin)
                || (y1 < -margin && y2 < -margin)
                || (y1 > this.height + margin && y2 > this.height + margin);
    }

    // 只有一个来源时类型铺满整圈（见 NodeLayout.buildSingleSource），来源在正上方，直着连到下半圈的类型会横穿中心，所以先沿来源圈走弧再径直出去
    // 画线、出场动画、流光、屏幕外剔除都走 drawArcLink / arcLinkPoint
    private boolean isArcLink(MasteryNode node) {
        return this.sourceCount == 1 && node.type == MasteryNode.Type.TYPE
                && node.parent != null && node.parent.type == MasteryNode.Type.SOURCE;
    }

    private static double arcLinkSweep(MasteryNode node) {
        double sweep = Math.atan2(node.graphY, node.graphX) - Math.atan2(node.parent.graphY, node.parent.graphX);
        while (sweep > Math.PI) {
            sweep -= Math.PI * 2.0D;
        }
        while (sweep < -Math.PI) {
            sweep += Math.PI * 2.0D;
        }
        return sweep;
    }

    private static double[] arcLinkPoint(MasteryNode node, double t) {
        double rs = Math.hypot(node.parent.graphX, node.parent.graphY);
        double a0 = Math.atan2(node.parent.graphY, node.parent.graphX);
        double sweep = arcLinkSweep(node);
        double a1 = a0 + sweep;
        double arcLength = rs * Math.abs(sweep);
        double radial = Math.max(0.0D, Math.hypot(node.graphX, node.graphY) - rs);
        double reach = Mth.clamp(t, 0.0D, 1.0D) * (arcLength + radial);
        if (reach <= arcLength && arcLength > 1.0E-6D) {
            double angle = a0 + sweep * (reach / arcLength);
            return new double[]{Math.cos(angle) * rs, Math.sin(angle) * rs};
        }
        double r = rs + Math.min(radial, reach - arcLength);
        return new double[]{Math.cos(a1) * r, Math.sin(a1) * r};
    }

    private void drawArcLink(BufferBuilder buffer, Matrix4f matrix, MasteryNode node,
                             float appear, float width, int argb) {
        double rs = Math.hypot(node.parent.graphX, node.parent.graphY);
        double a0 = Math.atan2(node.parent.graphY, node.parent.graphX);
        double sweep = arcLinkSweep(node);
        double a1 = a0 + sweep;
        double arcLength = rs * Math.abs(sweep);
        double radial = Math.max(0.0D, Math.hypot(node.graphX, node.graphY) - rs);
        double reach = appear * (arcLength + radial);
        float cx = (float) toScreenX(0.0D);
        float cy = (float) toScreenY(0.0D);
        float half = width / 2.0F;

        if (arcLength > 1.0E-6D) {
            double drawn = sweep * Math.min(1.0D, reach / arcLength);
            double start = drawn >= 0.0D ? a0 : a0 + drawn;
            double span = Math.abs(drawn);
            float screenRing = (float) (rs * this.zoom);
            if (span > 0.0D && !isArcOffScreen(cx, cy, screenRing + half, start, span, width)) {
                RenderUtil.ring(buffer, matrix, cx, cy, screenRing - half, screenRing + half, argb, start, span);
            }
        }
        if (reach > arcLength && radial > 0.0D) {
            double outer = rs + Math.min(radial, reach - arcLength);
            float x1 = (float) toScreenX(Math.cos(a1) * rs);
            float y1 = (float) toScreenY(Math.sin(a1) * rs);
            float x2 = (float) toScreenX(Math.cos(a1) * outer);
            float y2 = (float) toScreenY(Math.sin(a1) * outer);
            if (!isSegmentOffScreen(x1, y1, x2, y2)) {
                RenderUtil.line(buffer, matrix, x1, y1, x2, y2, width, argb);
            }
        }
    }

    // 和 isSegmentOffScreen 一样只求便宜、不误杀；外接矩形按弧的外沿算，朝圆心的内沿近了一整条线宽，留边要加上线宽
    // 放到最大时线有十几二十像素宽，只留几像素会把贴着屏幕边的弧误剔掉
    private boolean isArcOffScreen(float cx, float cy, float radius, double start, double span, float width) {
        double minX = Math.min(Math.cos(start), Math.cos(start + span));
        double maxX = Math.max(Math.cos(start), Math.cos(start + span));
        double minY = Math.min(Math.sin(start), Math.sin(start + span));
        double maxY = Math.max(Math.sin(start), Math.sin(start + span));
        double quarter = Math.PI / 2.0D;
        for (long k = (long) Math.ceil(start / quarter); k * quarter <= start + span; k++) {
            double angle = k * quarter;
            minX = Math.min(minX, Math.cos(angle));
            maxX = Math.max(maxX, Math.cos(angle));
            minY = Math.min(minY, Math.sin(angle));
            maxY = Math.max(maxY, Math.sin(angle));
        }
        float margin = 8.0F + width;
        return cx + maxX * radius < -margin || cx + minX * radius > this.width + margin
                || cy + maxY * radius < -margin || cy + minY * radius > this.height + margin;
    }

    private boolean isOffScreen(float sx, float sy, float margin) {
        return sx + margin < 0.0F || sx - margin > this.width
                || sy + margin < 0.0F || sy - margin > this.height;
    }

    private String trimToWidth(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        return this.font.plainSubstrByWidth(text, Math.max(4, maxWidth - this.font.width(".."))) + "..";
    }


    private int levelOf(MasteryNode node) {
        if (node.cachedLevelStamp == this.frameStamp) {
            return node.cachedLevel;
        }
        String key = node.dataKey();
        int level = 0;
        if (key != null) {
            MasteryData data = this.data;
            level = switch (node.type) {
                case SOURCE -> data.getOverallLevel(key);
                case TYPE -> data.getTypeLevel(key);
                case WEAPON -> data.getWeaponLevel(key);
                default -> 0;
            };
        }
        node.cachedLevel = level;
        node.cachedLevelStamp = this.frameStamp;
        return level;
    }

    // 按节点数据键缓存到本帧结束：同一个节点在一帧里会被文字层反复问到，来源节点一次统计要遍历它下面所有武器
    @Nullable
    private Aggregate aggregateOf(MasteryNode node, int maxLevel) {
        String key = node.dataKey();
        if (key == null) {
            return null;
        }
        Aggregate cached = this.frameAggregates.get(key);
        if (cached != null) {
            return cached;
        }

        List<WeaponEntry> weapons;
        if (node.type == MasteryNode.Type.SOURCE) {
            weapons = node.source == null ? List.of() : node.source.allWeapons();
        } else {
            weapons = node.typeGroup == null ? List.of() : node.typeGroup.weapons();
        }
        if (weapons.isEmpty()) {
            return null;
        }

        MasteryData data = this.data;
        int levelSum = 0;
        for (WeaponEntry entry : weapons) {
            levelSum += data.getWeaponLevel(entry.key());
        }
        Aggregate aggregate = new Aggregate(levelSum, weapons.size() * Math.max(1, maxLevel));
        this.frameAggregates.put(key, aggregate);
        return aggregate;
    }

    private double progressOf(MasteryNode node) {
        if (node.type == MasteryNode.Type.INFO) {
            Progress progress = frameProgress();
            return progress.total() <= 0 ? 0.0D : (double) progress.unlocked() / progress.total();
        }
        String key = node.dataKey();
        if (key == null) {
            return 0.0D;
        }
        MasteryData data = this.data;
        MasteryConfig.Snapshot snapshot = ClientMasteryCache.snapshot();
        LevelCurve curve = switch (node.type) {
            case SOURCE -> snapshot.overallCurve();
            case TYPE -> snapshot.typeCurve();
            default -> snapshot.weaponCurve();
        };
        long xp = switch (node.type) {
            case SOURCE -> data.getOverallXp(key);
            case TYPE -> data.getTypeXp(key);
            case WEAPON -> data.getWeaponXp(key);
            default -> 0L;
        };
        long span = curve.xpForCurrentLevelSpan(xp);
        if (span <= 0L) {
            return xp > 0L ? 1.0D : 0.0D;
        }
        return Mth.clamp((double) curve.xpInCurrentLevel(xp) / (double) span, 0.0D, 1.0D);
    }

    private static String trimNumber(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.005D) {
            return String.valueOf((long) Math.rint(value));
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }

    // 统计要遍历全部武器，中心节点的填充和说明面板每帧各调一次，不缓存每帧白跑两遍
    private Progress frameProgress() {
        if (this.frameProgress == null) {
            this.frameProgress = collectProgress();
        }
        return this.frameProgress;
    }

    private Progress collectProgress() {
        MasteryData data = this.data;
        int total = 0;
        int unlocked = 0;
        int levelSum = 0;
        int maxed = 0;
        int maxLevel = ClientMasteryCache.snapshot().maxLevel;
        for (WeaponSource source : ClientWeaponRegistry.sources()) {
            for (WeaponEntry entry : source.allWeapons()) {
                total++;
                int level = data.getWeaponLevel(entry.key());
                if (level > 0) {
                    unlocked++;
                    levelSum += level;
                }
                if (level >= maxLevel) {
                    maxed++;
                }
            }
        }
        return new Progress(total, unlocked, levelSum, maxed);
    }

    private record Progress(int total, int unlocked, int levelSum, int maxed) {
    }

    // 静态：关掉界面再打开、点别的节点再回来仍停在刚才那页，看完玩法的人不用每次切回去
    private enum InfoTab {

        PROGRESS("gui.albionmastery.panel.tab_progress"),

        RULES("gui.albionmastery.panel.tab_rules"),

        HOWTO("gui.albionmastery.panel.tab_howto");

        private final String key;

        InfoTab(String key) {
            this.key = key;
        }

        String key() {
            return this.key;
        }
    }

    private record InfoTabHit(InfoTab tab, int left, int right, int top, int bottom) {
    }

    private record SpecButton(String typeKey, @Nullable WeaponEntry weapon, int top, int height) {
    }

    private record AdminAction(String id, Component label, C2SAdminActionPacket.Action action, String key,
                               String typeKey, int value, boolean confirm) {
    }

    // 横向是屏幕坐标，纵向是内容坐标
    private record AdminButton(AdminAction action, int left, int right, int top, int height) {
    }

    private record ViewState(double zoom, double panX, double panY, @Nullable String selectedKey) {
    }

    private record Aggregate(int levelSum, int maxSum) {
    }

    private static String perLevel(double value) {
        return String.format(Locale.ROOT, "+%.1f%%", value * 100.0D);
    }

    public static String formatPercent(double value) {
        return String.format(Locale.ROOT, "%+.1f%%", value * 100.0D);
    }
}
