package com.flameforge.albionmastery.client.screen;

import com.flameforge.albionmastery.client.KeyBindings;
import com.flameforge.albionmastery.client.rank.ClientRank;
import com.flameforge.albionmastery.client.rank.RankEmblem;
import com.flameforge.albionmastery.leaderboard.LeaderboardPeriod;
import com.flameforge.albionmastery.leaderboard.LeaderboardRow;
import com.flameforge.albionmastery.leaderboard.LeaderboardSort;
import com.flameforge.albionmastery.mastery.rank.MasteryRank;
import com.flameforge.albionmastery.network.C2SRequestLeaderboardPacket;
import com.flameforge.albionmastery.network.C2SRequestPlayerMasteryPacket;
import com.flameforge.albionmastery.network.NetworkHandler;
import com.flameforge.albionmastery.network.S2CLeaderboardPacket;
import com.flameforge.albionmastery.client.PlayerSkins;
import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

// 搜索交给服务端，名次照整张榜算，前一百名以外的人也能搜到。
// 只在界面开着时处理回包，关了之后晚到的包丢掉。
public class LeaderboardScreen extends Screen {

    private static final int HEADER_HEIGHT = 20;

    private static final int PERIOD_TABS_TOP = HEADER_HEIGHT + 6;

    private static final int TAB_HEIGHT = 16;

    private static final int TAB_ROW_GAP = 4;

    private static final int TAB_GAP = 4;

    private static final int LIST_GAP = 8;

    private static final int FOOTER_HEIGHT = 34;

    private static final int LIST_MAX_WIDTH = 480;

    private static final int ROW_HEIGHT = 34;

    private static final float BADGE_RADIUS = 9.0F;

    private static final int BADGE_INSET = 16;

    // 躲开前三名徽章绕圈的星点，别贴太近
    private static final int FACE_INSET = 37;
    private static final int FACE_SIZE = 12;

    private static final int NAME_INSET = FACE_INSET + FACE_SIZE + 5;

    private static final float SMALL_SCALE = 0.75F;

    private static final int TOP_STARS = 4;

    private static final double SCROLL_STEP = 24.0D;

    private static final int BUTTON_WIDTH = 74;
    private static final int BUTTON_HEIGHT = 17;

    // 服务端另有一道冷却，这里只是别让玩家白点
    private static final long CLIENT_COOLDOWN_MS = 2000L;

    private static final long REQUEST_TIMEOUT_MS = 8000L;

    private static final long NOTICE_MS = 3000L;

    private static final int TOP_BADGE_RANK = 10;

    private static final int SEARCH_MIN_WIDTH = 90;
    private static final int SEARCH_MAX_WIDTH = 150;

    private static final int SEARCH_HEIGHT = 14;

    private static final int SEARCH_CLEAR_WIDTH = 12;

    // 服务端对要榜单有限流，边打边搜会被挡
    private static final long SEARCH_DEBOUNCE_MS = 600L;

    private static final float RANK_EMBLEM_SIZE = 16.0F;

    private static final int RANK_EMBLEM_GAP = 5;

    private static final int RANK_BAR_MIN_WIDTH = 16;

    @Nullable
    private final Screen parent;

    private LeaderboardPeriod period = LeaderboardPeriod.ALL;

    // 只有专用服务端才有，由回包告知；回包前当没有，单人世界不会出现这排按钮
    private boolean periodsEnabled;

    private LeaderboardSort sort = LeaderboardSort.defaultFor(LeaderboardPeriod.ALL);

    private List<LeaderboardRow> rows = List.of();

    private int selfRank;

    @Nullable
    private LeaderboardRow selfRow;

    private int total;

    // 看整张榜时为 null，名次就是下标 + 1
    @Nullable
    private int[] ranks;

    private String activeQuery = "";

    private int matched;

    @Nullable
    private EditBox searchBox;

    private String sentQuery = "";

    private long searchDueMs;

    private long retryDueMs;

    private long retryDelayMs = CLIENT_COOLDOWN_MS;

    // 和按钮上选中的 period / sort 分开存：点了按钮到回包之间行还是旧的，右侧大数字、徽章文字得跟着行走
    private LeaderboardPeriod shownPeriod = LeaderboardPeriod.ALL;
    private LeaderboardSort shownSort = LeaderboardSort.defaultFor(LeaderboardPeriod.ALL);

    // 整列对齐，换了一批行、窗口缩放时作废
    private int rankColumnWidth = -1;

    private State state = State.LOADING;

    // init 在窗口大小变化时会反复调用，别每次都发
    private boolean requestedOnce;

    private long lastListRequestMs;

    private long lastPlayerRequestMs;

    private long waitingSinceMs;

    @Nullable
    private UUID loadingPlayer;

    @Nullable
    private Component notice;
    private long noticeUntilMs;

    private double scroll;

    private int mouseXNow;
    private int mouseYNow;

    public LeaderboardScreen(@Nullable Screen parent) {
        super(Component.translatable("gui.albionmastery.leaderboard.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        // 专精界面共用自己的界面缩放：先换档，宽高按换完的这一档重算
        int[] scaled = ScreenScale.apply(this.minecraft);
        this.width = scaled[0];
        this.height = scaled[1];
        this.rankColumnWidth = -1;
        // 窗口缩放会重新 init，框里的字和焦点都得接着用
        String previous = this.searchBox == null ? "" : this.searchBox.getValue();
        boolean wasFocused = this.searchBox != null && this.searchBox.isFocused();
        this.searchBox = new EditBox(this.font, searchLeft() + 5, searchTop() + 3,
                searchWidth() - 5 - SEARCH_CLEAR_WIDTH, SEARCH_HEIGHT - 6,
                Component.translatable("gui.albionmastery.leaderboard.search"));
        this.searchBox.setHint(Component.translatable("gui.albionmastery.leaderboard.search")
                .withStyle(ChatFormatting.DARK_GRAY));
        this.searchBox.setBordered(false);
        this.searchBox.setTextColor(MasteryPalette.TEXT & 0xFFFFFF);
        this.searchBox.setMaxLength(C2SRequestLeaderboardPacket.MAX_QUERY);
        this.searchBox.setValue(previous);
        // 先填旧值再挂回调，不然缩放一下窗口就会被当成「改了搜索词」
        this.searchBox.setResponder(text -> this.searchDueMs = Util.getMillis() + SEARCH_DEBOUNCE_MS);
        addRenderableWidget(this.searchBox);
        if (wasFocused) {
            setFocused(this.searchBox);
        }
        if (!this.requestedOnce) {
            this.requestedOnce = true;
            // 第一次不受客户端冷却限制，打开就该立刻去要
            this.lastListRequestMs = 0L;
            requestList(this.period, this.sort);
        }
    }

    @Override
    public void removed() {
        super.removed();
        // 接着打开的若是别的专精界面，它的 init 会再换过来，中间不出帧
        ScreenScale.restore(Minecraft.getInstance());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        // 返回上一层而不是直接关掉：从专精界面进来的，退出去还应该在专精界面
        if (this.parent != null) {
            Minecraft.getInstance().setScreen(this.parent);
        } else {
            super.onClose();
        }
    }

    private void requestList(LeaderboardPeriod wantedPeriod, LeaderboardSort wantedSort) {
        long now = Util.getMillis();
        if (now - this.lastListRequestMs < CLIENT_COOLDOWN_MS) {
            // 冷却中不丢请求，冷却一过自动补发；补发取那一刻选中的范围、排序和搜索词，
            // 所以连点几个按钮只发最后一次
            this.retryDueMs = Math.max(this.retryDueMs, this.lastListRequestMs + CLIENT_COOLDOWN_MS);
            return;
        }
        this.retryDueMs = 0L;
        this.lastListRequestMs = now;
        this.waitingSinceMs = now;
        if (this.rows.isEmpty()) {
            this.state = State.LOADING;
        }
        // 切榜、刷新也按框里当前的词来：搜着「abc」切到周榜，看到的还是周榜里的「abc」
        this.sentQuery = currentQuery();
        this.searchDueMs = 0L;
        NetworkHandler.sendToServer(new C2SRequestLeaderboardPacket(wantedPeriod, wantedSort, this.sentQuery));
    }

    private String currentQuery() {
        return this.searchBox == null ? this.sentQuery : this.searchBox.getValue().trim();
    }

    private void submitSearch() {
        this.searchDueMs = Util.getMillis();
        tickSearch(this.searchDueMs);
    }

    private void tickSearch(long now) {
        if (this.searchDueMs == 0L || now < this.searchDueMs) {
            return;
        }
        if (currentQuery().equals(this.sentQuery)) {
            this.searchDueMs = 0L;
            return;
        }
        if (now - this.lastListRequestMs < CLIENT_COOLDOWN_MS) {
            return;
        }
        this.scroll = 0.0D;
        requestList(this.period, this.sort);
    }

    private void requestPlayer(LeaderboardRow row) {
        long now = Util.getMillis();
        if (this.loadingPlayer != null || now - this.lastPlayerRequestMs < CLIENT_COOLDOWN_MS) {
            showNotice(Component.translatable("gui.albionmastery.leaderboard.too_fast"));
            return;
        }
        this.lastPlayerRequestMs = now;
        this.loadingPlayer = row.uuid();
        NetworkHandler.sendToServer(new C2SRequestPlayerMasteryPacket(row.uuid()));
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    public void onRowsReceived(S2CLeaderboardPacket.Status status, boolean hasPeriods,
                               LeaderboardPeriod newPeriod, LeaderboardSort newSort,
                               List<LeaderboardRow> newRows, @Nullable int[] newRanks, int rank,
                               @Nullable LeaderboardRow self, int newTotal, String query, int newMatched) {
        this.waitingSinceMs = 0L;
        this.rankColumnWidth = -1;
        switch (status) {
            case OK -> {
                if (newSort != this.shownSort || newPeriod != this.shownPeriod || !query.equals(this.activeQuery)) {
                    this.scroll = 0.0D;
                }
                this.retryDelayMs = CLIENT_COOLDOWN_MS;
                this.shownPeriod = newPeriod;
                this.shownSort = newSort;
                this.ranks = newRanks != null && newRanks.length == newRows.size() ? newRanks : null;
                this.activeQuery = query;
                this.matched = newMatched;
                this.periodsEnabled = hasPeriods;
                // 按钮只在服务端没有日 / 周 / 月榜时被拉回总榜，否则回包晚到会把玩家刚点的按钮又跳回去
                if (!hasPeriods) {
                    this.period = LeaderboardPeriod.ALL;
                }
                this.rows = new ArrayList<>(newRows);
                this.selfRank = rank;
                this.selfRow = self;
                this.total = newTotal;
                this.state = this.rows.isEmpty() ? State.EMPTY : State.READY;
            }
            case DISABLED -> {
                this.rows = List.of();
                this.state = State.DISABLED;
            }
            case TOO_FAST -> {
                // 被服务端限流（它的冷却可能比客户端长）：过一会儿自动补发，越拒等得越久。
                // 第一次打开就被拒时界面停在「加载中」，不补发会一直停着
                this.sentQuery = this.activeQuery;
                this.retryDueMs = Util.getMillis() + this.retryDelayMs;
                this.retryDelayMs = Math.min(this.retryDelayMs * 2L, 16_000L);
            }
        }
    }

    public void onPlayerLoaded(UUID uuid) {
        if (uuid.equals(this.loadingPlayer)) {
            this.loadingPlayer = null;
        }
    }

    public void onPlayerTooFast(UUID uuid) {
        if (uuid.equals(this.loadingPlayer)) {
            this.loadingPlayer = null;
        }
        showNotice(Component.translatable("gui.albionmastery.leaderboard.too_fast"));
    }

    public void onPlayerMissing(UUID uuid) {
        if (uuid.equals(this.loadingPlayer)) {
            this.loadingPlayer = null;
        }
        showNotice(Component.translatable("gui.albionmastery.leaderboard.player_missing"));
    }

    private void showNotice(Component text) {
        this.notice = text;
        this.noticeUntilMs = Util.getMillis() + NOTICE_MS;
    }

    private int sortTabsTop() {
        return this.periodsEnabled ? PERIOD_TABS_TOP + TAB_HEIGHT + TAB_ROW_GAP : PERIOD_TABS_TOP;
    }

    private int listTop() {
        return sortTabsTop() + TAB_HEIGHT + LIST_GAP;
    }

    private int listWidth() {
        return Math.min(LIST_MAX_WIDTH, this.width - 32);
    }

    private int listLeft() {
        return (this.width - listWidth()) / 2;
    }

    private int listRight() {
        return listLeft() + listWidth();
    }

    private int listBottom() {
        return this.height - FOOTER_HEIGHT - 6;
    }

    private boolean hasStickySelf() {
        // 搜索时只看搜出来的人；自己要是匹配，本来就在列表里
        return this.activeQuery.isEmpty() && this.selfRow != null && this.selfRank > this.rows.size();
    }

    private int rankAt(int index) {
        return this.ranks != null && index < this.ranks.length ? this.ranks[index] : index + 1;
    }

    private int searchWidth() {
        return Mth.clamp(this.width / 4, SEARCH_MIN_WIDTH, SEARCH_MAX_WIDTH);
    }

    private int searchLeft() {
        return this.width - 10 - searchWidth();
    }

    private int searchTop() {
        return (HEADER_HEIGHT - SEARCH_HEIGHT) / 2;
    }

    private int searchClearLeft() {
        return searchLeft() + searchWidth() - SEARCH_CLEAR_WIDTH;
    }

    private int scrollBottom() {
        return hasStickySelf() ? listBottom() - ROW_HEIGHT - 8 : listBottom();
    }

    private int contentHeight() {
        return this.rows.size() * ROW_HEIGHT;
    }

    private int viewportHeight() {
        return Math.max(1, scrollBottom() - listTop());
    }

    private double maxScroll() {
        return Math.max(0.0D, contentHeight() - viewportHeight());
    }

    // 每个时间范围的默认排序放最前，其余按枚举顺序；
    // 枚举本身的顺序不能动，序号要进网络包
    private List<LeaderboardSort> visibleSorts() {
        LeaderboardSort lead = LeaderboardSort.defaultFor(this.period);
        List<LeaderboardSort> ordered = new ArrayList<>();
        ordered.add(lead);
        for (LeaderboardSort value : LeaderboardSort.values()) {
            if (value != lead && value.supports(this.period)) {
                ordered.add(value);
            }
        }
        return ordered;
    }

    private int[][] tabBounds(List<Component> labels) {
        int[][] bounds = new int[labels.size()][2];
        int cursor = listLeft();
        for (int i = 0; i < labels.size(); i++) {
            int width = this.font.width(labels.get(i)) + 14;
            bounds[i][0] = cursor;
            bounds[i][1] = cursor + width;
            cursor += width + TAB_GAP;
        }
        return bounds;
    }

    private List<Component> periodLabels() {
        List<Component> labels = new ArrayList<>();
        for (LeaderboardPeriod value : LeaderboardPeriod.values()) {
            labels.add(Component.translatable(value.nameKey()));
        }
        return labels;
    }

    private List<Component> sortLabels() {
        List<Component> labels = new ArrayList<>();
        for (LeaderboardSort value : visibleSorts()) {
            labels.add(Component.translatable(value.nameKey()));
        }
        return labels;
    }

    // 总榜默认看段位，日 / 周 / 月榜默认看经验：点进日榜想看的是今天谁刷得最多，不是谁凑巧刚好差一点升级
    private static LeaderboardSort carrySort(LeaderboardSort current, LeaderboardPeriod from,
                                             LeaderboardPeriod to) {
        LeaderboardSort next = current == LeaderboardSort.defaultFor(from)
                ? LeaderboardSort.defaultFor(to) : current;
        return next.supports(to) ? next : LeaderboardSort.defaultFor(to);
    }

    private boolean isRankView() {
        return this.shownSort == LeaderboardSort.RANK && this.shownSort.supports(this.shownPeriod);
    }

    // 按服务端下发的每级段位经验换算，和对方自己看到的一致
    private static long rankXpOf(LeaderboardRow row) {
        return ClientRank.rankXpForLevelSum(row.levelSum());
    }

    // 传奇段位的名字里已经带序号（「传奇 3」），再写「段位 33」反而困惑，所以只写「段位」
    private static Component masteryRankLabel(int masteryRank) {
        if (MasteryRank.isLegendary(masteryRank)) {
            return Component.translatable(LeaderboardSort.RANK.nameKey());
        }
        return Component.translatable("gui.albionmastery.leaderboard.mastery_rank_number", masteryRank);
    }

    private int rankColumnWidth() {
        if (this.rankColumnWidth < 0) {
            int widest = 0;
            for (LeaderboardRow row : this.rows) {
                widest = Math.max(widest, rankCellWidth(row));
            }
            if (this.selfRow != null) {
                widest = Math.max(widest, rankCellWidth(this.selfRow));
            }
            this.rankColumnWidth = widest;
        }
        // 封顶四分之一行宽，别把名字那一栏挤没了
        return Math.min(this.rankColumnWidth, listWidth() / 4);
    }

    private int rankCellWidth(LeaderboardRow row) {
        int masteryRank = MasteryRank.rankFor(rankXpOf(row));
        int nameWidth = this.font.width(MasteryRank.name(masteryRank));
        int labelWidth = (int) Math.ceil(this.font.width(masteryRankLabel(masteryRank)) * SMALL_SCALE);
        return Math.max(nameWidth, labelWidth + 3 + RANK_BAR_MIN_WIDTH);
    }

    private int rankBlockWidth() {
        return rankColumnWidth() + RANK_EMBLEM_GAP + (int) Math.ceil(RANK_EMBLEM_SIZE) + 6;
    }

    private static Component rankStatsText(long rankXp, int masteryRank) {
        if (masteryRank >= MasteryRank.MAX_RANK) {
            return Component.translatable("gui.albionmastery.leaderboard.row_mastery_rank_max", grouped(rankXp));
        }
        long toNext = Math.max(0L, MasteryRank.xpForRank(masteryRank + 1) - rankXp);
        return Component.translatable("gui.albionmastery.leaderboard.row_mastery_rank",
                grouped(rankXp), grouped(toNext));
    }

    private static String grouped(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    private String headlineText(LeaderboardRow row) {
        long value = this.shownSort.headline(row);
        return this.shownSort == LeaderboardSort.XP ? compactXp(value) : String.valueOf(value);
    }

    private static String compactXp(long value) {
        if (value < 10_000L) {
            return String.valueOf(value);
        }
        if (value < 1_000_000L) {
            return oneDecimal(value / 1_000.0D) + "K";
        }
        if (value < 1_000_000_000L) {
            return oneDecimal(value / 1_000_000.0D) + "M";
        }
        return oneDecimal(value / 1_000_000_000.0D) + "B";
    }

    // 用 Locale.ROOT：有些区域小数点是逗号，"1,2M" 会被当成两个数
    private static String oneDecimal(double value) {
        String text = String.format(Locale.ROOT, "%.1f", value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }

    private int refreshButtonX() {
        return this.width - BUTTON_WIDTH - 12;
    }

    private int backButtonX() {
        return 12;
    }

    private int footerButtonY() {
        return this.height - BUTTON_HEIGHT - 12;
    }

    private boolean isOn(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // 界面自己铺底，不要原版的模糊和菜单背景；super.render 开头会调这里，不覆盖的话背景会盖在内容上面
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.mouseXNow = mouseX;
        this.mouseYNow = mouseY;
        long now = Util.getMillis();
        tickTimeouts(now);
        tickSearch(now);
        if (this.retryDueMs != 0L && now >= this.retryDueMs) {
            this.retryDueMs = 0L;
            requestList(this.period, this.sort);
        }

        MasteryPalette.drawBackground(guiGraphics, this.width, this.height);
        drawHeader(guiGraphics, now);
        drawTabs(guiGraphics, mouseX, mouseY);
        drawList(guiGraphics, now);
        drawFooter(guiGraphics, mouseX, mouseY, now);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    private void tickTimeouts(long now) {
        if (this.waitingSinceMs != 0L && now - this.waitingSinceMs > REQUEST_TIMEOUT_MS) {
            this.waitingSinceMs = 0L;
            if (this.state == State.LOADING) {
                this.state = State.TIMEOUT;
            } else {
                showNotice(Component.translatable("gui.albionmastery.leaderboard.timeout"));
            }
        }
        if (this.loadingPlayer != null && now - this.lastPlayerRequestMs > REQUEST_TIMEOUT_MS) {
            this.loadingPlayer = null;
            showNotice(Component.translatable("gui.albionmastery.leaderboard.timeout"));
        }
    }

    private void drawHeader(GuiGraphics guiGraphics, long now) {
        guiGraphics.fill(0, 0, this.width, HEADER_HEIGHT, MasteryPalette.PANEL);
        guiGraphics.fill(0, HEADER_HEIGHT - 1, this.width, HEADER_HEIGHT, MasteryPalette.EDGE);

        int textY = (HEADER_HEIGHT - this.font.lineHeight) / 2 + 1;
        int cursor = 10;
        guiGraphics.drawString(this.font, this.title, cursor, textY, MasteryPalette.GOLD_BRIGHT, false);
        cursor += this.font.width(this.title) + 10;

        int limit = searchLeft() - 10;
        if (this.state == State.READY || this.state == State.EMPTY) {
            Component count = this.activeQuery.isEmpty()
                    ? Plural.component("gui.albionmastery.leaderboard.header_total", this.total, this.total)
                    : Component.translatable("gui.albionmastery.leaderboard.header_search",
                            this.activeQuery, this.matched);
            cursor = drawHeaderChip(guiGraphics, count, cursor, textY,
                    this.activeQuery.isEmpty() ? MasteryPalette.TEXT : MasteryPalette.GOLD_BRIGHT, limit);
            Component mine = this.selfRank > 0
                    ? Component.translatable("gui.albionmastery.leaderboard.header_rank", this.selfRank)
                    : Component.translatable("gui.albionmastery.leaderboard.header_unranked");
            cursor = drawHeaderChip(guiGraphics, mine, cursor, textY,
                    this.selfRank > 0 ? MasteryPalette.GOLD : MasteryPalette.TEXT_DIM, limit);
        }

        drawSearchFrame(guiGraphics, textY);

        if (this.waitingSinceMs != 0L) {
            int dots = (int) ((now / 350L) % 4L);
            String text = Component.translatable("gui.albionmastery.leaderboard.loading").getString()
                    + ".".repeat(dots);
            int textX = limit - this.font.width(text.substring(0, text.length() - dots) + "...");
            if (textX >= cursor) {
                guiGraphics.drawString(this.font, text, textX, textY, MasteryPalette.TEXT_DIM, false);
            }
        }
    }

    private int drawHeaderChip(GuiGraphics guiGraphics, Component text, int x, int y, int color, int limit) {
        int textX = x + this.font.width("\u00B7") + 6;
        if (textX + this.font.width(text) > limit) {
            return x;
        }
        guiGraphics.drawString(this.font, "\u00B7", x, y, MasteryPalette.GOLD_DARK, false);
        guiGraphics.drawString(this.font, text, textX, y, color, false);
        return textX + this.font.width(text) + 10;
    }

    // 原版的灰边黑底和这套配色不搭，自己画
    private void drawSearchFrame(GuiGraphics guiGraphics, int textY) {
        boolean focused = this.searchBox != null && this.searchBox.isFocused();
        boolean searching = !this.activeQuery.isEmpty();
        int border = focused || searching ? MasteryPalette.GOLD : MasteryPalette.GOLD_DARK;
        drawFramedBox(guiGraphics, searchLeft(), searchTop(), searchWidth(), SEARCH_HEIGHT, MasteryPalette.withAlpha(MasteryPalette.PANEL, 0xC0), border);
        if (this.searchBox != null && !this.searchBox.getValue().isEmpty()) {
            boolean hover = isOn(this.mouseXNow, this.mouseYNow, searchClearLeft(), searchTop(),
                    SEARCH_CLEAR_WIDTH, SEARCH_HEIGHT);
            guiGraphics.drawCenteredString(this.font, "\u00D7", searchClearLeft() + SEARCH_CLEAR_WIDTH / 2 - 1,
                    textY, hover ? MasteryPalette.GOLD_BRIGHT : MasteryPalette.TEXT_DIM);
        }
    }

    private void drawTabs(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int firstRowRight;
        if (this.periodsEnabled) {
            List<Component> periodLabels = periodLabels();
            int[][] periodBounds = tabBounds(periodLabels);
            LeaderboardPeriod[] periods = LeaderboardPeriod.values();
            for (int i = 0; i < periods.length; i++) {
                drawTab(guiGraphics, periodLabels.get(i), periodBounds[i][0], periodBounds[i][1],
                        PERIOD_TABS_TOP, periods[i] == this.period, mouseX, mouseY);
            }
            firstRowRight = periodBounds[periodBounds.length - 1][1];
        } else {
            firstRowRight = 0;
        }

        List<LeaderboardSort> sorts = visibleSorts();
        List<Component> sortLabels = sortLabels();
        int[][] sortBounds = tabBounds(sortLabels);
        int sortTop = sortTabsTop();
        for (int i = 0; i < sorts.size(); i++) {
            drawTab(guiGraphics, sortLabels.get(i), sortBounds[i][0], sortBounds[i][1],
                    sortTop, sorts.get(i) == this.sort, mouseX, mouseY);
        }
        if (!this.periodsEnabled) {
            firstRowRight = sortBounds[sortBounds.length - 1][1];
        }

        Component hint = Component.translatable("gui.albionmastery.leaderboard.hint");
        int hintWidth = (int) (this.font.width(hint) * SMALL_SCALE);
        int hintX = listRight() - hintWidth;
        if (hintX > firstRowRight + 10) {
            drawScaled(guiGraphics, hint, hintX, PERIOD_TABS_TOP + (TAB_HEIGHT - 6) / 2 + 1, SMALL_SCALE,
                    MasteryPalette.TEXT_DIM);
        }
    }

    private void drawTab(GuiGraphics guiGraphics, Component label, int left, int right, int top,
                         boolean active, int mouseX, int mouseY) {
        boolean hover = isOn(mouseX, mouseY, left, top, right - left, TAB_HEIGHT);
        int fill = active ? 0x40E8C25A : (hover ? MasteryPalette.withAlpha(MasteryPalette.PANEL_HOVER, 0xF0) : MasteryPalette.withAlpha(MasteryPalette.PANEL, 0xC0));
        int border = active ? MasteryPalette.GOLD_BRIGHT : (hover ? MasteryPalette.GOLD : MasteryPalette.GOLD_DARK);
        drawFramedBox(guiGraphics, left, top, right - left, TAB_HEIGHT, fill, border);
        guiGraphics.drawCenteredString(this.font, label, (left + right) / 2,
                top + (TAB_HEIGHT - 8) / 2,
                active ? MasteryPalette.GOLD_BRIGHT : (hover ? MasteryPalette.TEXT : MasteryPalette.TEXT_DIM));
    }

    private void drawList(GuiGraphics guiGraphics, long now) {
        int left = listLeft();
        int right = listRight();
        int top = listTop();
        int bottom = listBottom();

        guiGraphics.fill(left - 4, top - 4, right + 4, bottom + 4, MasteryPalette.PANEL);
        guiGraphics.fill(left - 4, top - 4, right + 4, top - 3, MasteryPalette.EDGE);
        guiGraphics.fill(left - 4, bottom + 3, right + 4, bottom + 4, MasteryPalette.EDGE);
        guiGraphics.fill(left - 4, top - 4, left - 3, bottom + 4, MasteryPalette.EDGE);
        guiGraphics.fill(right + 3, top - 4, right + 4, bottom + 4, MasteryPalette.EDGE);

        if (this.state != State.READY) {
            drawCenteredState(guiGraphics, top, bottom, now);
            return;
        }

        this.scroll = Mth.clamp(this.scroll, 0.0D, maxScroll());
        int scrollBottom = scrollBottom();

        guiGraphics.enableScissor(left - 4, top, right + 4, scrollBottom);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, (float) -this.scroll, 0.0F);
        int y = top;
        for (int i = 0; i < this.rows.size(); i++) {
            int rank = rankAt(i);
            int screenTop = y - (int) Math.round(this.scroll);
            // 屏幕外的行不画，一百行全画一遍每帧要几百次文字绘制
            if (screenTop + ROW_HEIGHT >= top && screenTop <= scrollBottom) {
                drawRow(guiGraphics, this.rows.get(i), rank, left, y, right - left, now,
                        this.mouseYNow + this.scroll);
            }
            y += ROW_HEIGHT;
        }
        guiGraphics.pose().popPose();
        guiGraphics.disableScissor();

        if (maxScroll() > 0.0D) {
            drawScrollbar(guiGraphics, right + 1, top, scrollBottom);
        }

        if (hasStickySelf() && this.selfRow != null) {
            int sepY = scrollBottom + 3;
            guiGraphics.fill(left, sepY, right, sepY + 1, MasteryPalette.EDGE);
            guiGraphics.drawCenteredString(this.font, "\u00B7 \u00B7 \u00B7", (left + right) / 2,
                    sepY - 3, MasteryPalette.TEXT_DIM);
            drawRow(guiGraphics, this.selfRow, this.selfRank, left, bottom - ROW_HEIGHT,
                    right - left, now, this.mouseYNow);
        }
    }

    private void drawCenteredState(GuiGraphics guiGraphics, int top, int bottom, long now) {
        Component text;
        int color;
        switch (this.state) {
            case LOADING -> {
                int dots = (int) ((now / 350L) % 4L);
                text = Component.literal(Component.translatable("gui.albionmastery.leaderboard.loading")
                        .getString() + ".".repeat(dots));
                color = MasteryPalette.TEXT_DIM;
            }
            case DISABLED -> {
                text = Component.translatable("gui.albionmastery.leaderboard.disabled");
                color = MasteryPalette.WARN;
            }
            case EMPTY -> {
                if (!this.activeQuery.isEmpty()) {
                    text = Component.translatable("gui.albionmastery.leaderboard.search_empty", this.activeQuery);
                } else {
                    text = Component.translatable(this.shownPeriod.isDelta()
                            ? "gui.albionmastery.leaderboard.empty_period"
                            : "gui.albionmastery.leaderboard.empty");
                }
                color = MasteryPalette.TEXT_DIM;
            }
            case TIMEOUT -> {
                text = Component.translatable("gui.albionmastery.leaderboard.timeout");
                color = MasteryPalette.WARN;
            }
            default -> {
                return;
            }
        }
        guiGraphics.drawCenteredString(this.font, text, this.width / 2, (top + bottom) / 2 - 4, color);
    }

    private void drawRow(GuiGraphics guiGraphics, LeaderboardRow row, int rank,
                         int x, int y, int width, long now, double mouseY) {
        boolean self = isSelf(row);
        boolean hover = this.mouseXNow >= x && this.mouseXNow < x + width
                && mouseY >= y && mouseY < y + ROW_HEIGHT;
        boolean top3 = rank <= 3;
        boolean top10 = rank <= TOP_BADGE_RANK;

        if (top3) {
            guiGraphics.fill(x, y, x + width, y + ROW_HEIGHT, 0x18FFE9A8);
        }
        if (self) {
            guiGraphics.fill(x, y, x + width, y + ROW_HEIGHT, 0x30E8C25A);
            guiGraphics.fill(x - 3, y, x - 1, y + ROW_HEIGHT, MasteryPalette.GOLD);
        }
        if (hover) {
            guiGraphics.fill(x, y, x + width, y + ROW_HEIGHT, 0x1AFFFFFF);
        }
        guiGraphics.fill(x, y + ROW_HEIGHT - 1, x + width, y + ROW_HEIGHT, 0x406B5223);

        drawRankBadge(guiGraphics, rank, x + BADGE_INSET, y + ROW_HEIGHT / 2.0F, now);
        drawFace(guiGraphics, row, x + FACE_INSET, y + (ROW_HEIGHT - FACE_SIZE) / 2);

        int nameX = x + NAME_INSET;
        int line1 = y + 7;
        int nameColor = self ? MasteryPalette.GOLD_BRIGHT
                : (top3 ? MasteryPalette.GOLD_BRIGHT : (top10 ? MasteryPalette.GOLD : MasteryPalette.TEXT));
        boolean rankView = isRankView();
        int headlineWidth = rankView ? rankBlockWidth() : this.font.width(headlineText(row)) + 4;
        int nameBudget = width - NAME_INSET - headlineWidth - 8;
        String name = trimToWidth(row.name(), Math.max(30, nameBudget / 2));
        guiGraphics.drawString(this.font, name, nameX, line1, nameColor, false);
        int cursor = nameX + this.font.width(name) + 5;
        int rightLimit = x + width - headlineWidth - 6;

        if (top10) {
            Component badge = rankBadgeText(rank);
            if (cursor + plaqueWidth(badge) <= rightLimit) {
                cursor = drawPlaque(guiGraphics, badge, cursor, line1 - 1,
                        top3 ? rankColor(rank) : MasteryPalette.GOLD, top3) + 4;
            }
        }
        if (self) {
            Component you = Component.translatable("gui.albionmastery.leaderboard.you");
            if (cursor + plaqueWidth(you) <= rightLimit) {
                cursor = drawPlaque(guiGraphics, you, cursor, line1 - 1, MasteryPalette.GOLD, false) + 4;
            }
        }

        Component status;
        int statusColor;
        if (row.uuid().equals(this.loadingPlayer)) {
            status = Component.translatable("gui.albionmastery.leaderboard.opening");
            statusColor = MasteryPalette.GOLD;
        } else if (row.online()) {
            status = Component.translatable("gui.albionmastery.leaderboard.online");
            statusColor = 0xFF7BD37B;
        } else {
            status = timeAgo(row.updatedAt());
            statusColor = MasteryPalette.TEXT_DIM;
        }
        // 小字缩到 0.75 后比名字矮，往上提 1 像素，和名字、铭牌的视觉中线对齐
        if (cursor + this.font.width(status) * SMALL_SCALE < rightLimit) {
            drawScaled(guiGraphics, status, cursor, line1 + 1, SMALL_SCALE, statusColor);
        }

        if (rankView) {
            long rankXp = rankXpOf(row);
            int masteryRank = MasteryRank.rankFor(rankXp);
            drawRankCell(guiGraphics, masteryRank, rankXp, x, y, width, line1);
            int rankStatsBudget = (int) ((width - NAME_INSET - headlineWidth - 10) / SMALL_SCALE);
            drawScaled(guiGraphics,
                    Component.literal(trimToWidth(rankStatsText(rankXp, masteryRank).getString(), rankStatsBudget)),
                    nameX, line1 + 13, SMALL_SCALE, MasteryPalette.TEXT_DIM);
            return;
        }

        String headline = headlineText(row);
        int headlineX = x + width - 6 - this.font.width(headline);
        guiGraphics.drawString(this.font, headline, headlineX, line1,
                top3 ? rankColor(rank) : MasteryPalette.GOLD_BRIGHT, false);
        Component headlineLabel = Component.translatable(this.shownSort.nameKey());
        drawScaled(guiGraphics, headlineLabel,
                (int) (x + width - 6 - this.font.width(headlineLabel) * SMALL_SCALE),
                line1 + 13, SMALL_SCALE, MasteryPalette.TEXT_DIM);

        // 增量榜里特化数、满级类型仍是当前值不是增量，一起显示会让人以为特化也是这段时间点的，
        // 所以换一套只讲涨了什么的文案
        Component stats = this.shownPeriod.isDelta()
                ? Component.translatable("gui.albionmastery.leaderboard.row_stats_period",
                        compactXp(row.xpSum()), row.levelSum(), row.maxed(), row.unlocked())
                : Component.translatable("gui.albionmastery.leaderboard.row_stats",
                        row.maxed(), row.levelSum(), row.unlocked(), row.specCount());
        String line2 = stats.getString();
        int statsBudget = (int) ((width - NAME_INSET - headlineWidth - 40) / SMALL_SCALE);
        drawScaled(guiGraphics, Component.literal(trimToWidth(line2, statsBudget)),
                nameX, line1 + 13, SMALL_SCALE, MasteryPalette.TEXT_DIM);
    }

    private void drawRankCell(GuiGraphics guiGraphics, int masteryRank, long rankXp,
                              int x, int y, int width, int line1) {
        int column = rankColumnWidth();
        int right = x + width - 6;
        int columnLeft = right - column;
        int color = RankEmblem.primaryColor(masteryRank);

        RankEmblem.draw(guiGraphics, masteryRank, columnLeft - RANK_EMBLEM_GAP - RANK_EMBLEM_SIZE / 2.0F,
                y + ROW_HEIGHT / 2.0F, RANK_EMBLEM_SIZE, 1.0F);

        String name = trimToWidth(MasteryRank.name(masteryRank).getString(), column);
        guiGraphics.drawString(this.font, name, right - this.font.width(name), line1, color, false);

        Component label = masteryRankLabel(masteryRank);
        int labelX = right - (int) Math.ceil(this.font.width(label) * SMALL_SCALE);
        drawScaled(guiGraphics, label, labelX, line1 + 13, SMALL_SCALE, MasteryPalette.TEXT_DIM);

        int barRight = labelX - 3;
        if (barRight - columnLeft >= RANK_BAR_MIN_WIDTH) {
            int barTop = line1 + 15;
            guiGraphics.fill(columnLeft, barTop, barRight, barTop + 2,
                    RenderUtil.withAlpha(MasteryPalette.EDGE, 0.55F));
            int filled = Math.round((barRight - columnLeft) * MasteryRank.progress(rankXp));
            if (filled > 0) {
                guiGraphics.fill(columnLeft, barTop, columnLeft + filled, barTop + 2, color);
            }
        }
    }

    private void drawRankBadge(GuiGraphics guiGraphics, int rank, float cx, float cy, long now) {
        boolean top3 = rank <= 3;
        boolean top10 = rank <= TOP_BADGE_RANK;
        // 前三名不用亮底黑字：黑数字在一屏金色里像个洞
        int fill = top10 ? MasteryPalette.NODE_FILL : MasteryPalette.NODE_FILL_LOCKED;
        int outline = top3 ? rankColor(rank) : (top10 ? MasteryPalette.GOLD : MasteryPalette.GOLD_DARK);

        guiGraphics.flush();
        Matrix4f matrix = guiGraphics.pose().last().pose();
        BufferBuilder buffer = RenderUtil.begin();
        float[][] hex = RenderUtil.hexagon(cx, cy, BADGE_RADIUS);
        RenderUtil.polygon(buffer, matrix, RenderUtil.hexagon(cx, cy, BADGE_RADIUS + 2.0F),
                MasteryPalette.NODE_BACKPLATE);
        RenderUtil.polygon(buffer, matrix, hex, fill);
        if (top3) {
            RenderUtil.polygon(buffer, matrix, hex, RenderUtil.withAlpha(outline, 0.18F));
        }
        RenderUtil.polygonOutline(buffer, matrix, hex, top3 ? 1.8F : 1.2F, outline);

        if (top10) {
            float breathe = 0.5F + 0.5F * (float) Math.sin(now / 600.0D + rank * 0.9D);
            RenderUtil.polygonOutline(buffer, matrix,
                    RenderUtil.hexagon(cx, cy, BADGE_RADIUS + 3.0F + breathe * 1.5F), 1.0F,
                    RenderUtil.withAlpha(outline, 0.25F + 0.4F * breathe));
            if (top3) {
                RenderUtil.polygonOutline(buffer, matrix,
                        RenderUtil.hexagon(cx, cy, BADGE_RADIUS + 6.5F + (1.0F - breathe) * 2.0F), 1.0F,
                        RenderUtil.withAlpha(rankColor(rank), 0.12F + 0.25F * (1.0F - breathe)));
                int stars = rank == 1 ? TOP_STARS + 2 : TOP_STARS;
                double spin = now / (rank == 1 ? 1400.0D : 2000.0D) + rank;
                float star = rank == 1 ? 1.7F : 1.4F;
                for (int i = 0; i < stars; i++) {
                    double angle = spin + i * (Math.PI * 2.0D / stars);
                    float px = cx + (float) (Math.cos(angle) * (BADGE_RADIUS + 5.5F));
                    float py = cy + (float) (Math.sin(angle) * (BADGE_RADIUS + 5.5F));
                    RenderUtil.polygon(buffer, matrix, RenderUtil.hexagon(px, py, star),
                            RenderUtil.withAlpha(MasteryPalette.GOLD_WHITE, 0.45F + 0.45F * breathe));
                }
            }
        }
        RenderUtil.end();

        String text = String.valueOf(rank);
        float scale = text.length() >= 3 ? 0.7F : 1.0F;
        int color = top3 ? rankColor(rank) : (top10 ? MasteryPalette.GOLD_BRIGHT : MasteryPalette.TEXT_DIM);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(cx, cy - 4.0F * scale, 0.0F);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        guiGraphics.drawCenteredString(this.font, text, 0, 0, color);
        guiGraphics.pose().popPose();
    }

    private static int rankColor(int rank) {
        return switch (rank) {
            case 1 -> MasteryPalette.GOLD_WHITE;
            case 2 -> MasteryPalette.GOLD_BRIGHT;
            default -> MasteryPalette.GOLD;
        };
    }

    private Component rankBadgeText(int rank) {
        Component label = Component.translatable(this.shownPeriod.labelKey());
        return switch (rank) {
            case 1 -> Component.translatable("gui.albionmastery.leaderboard.badge_1", label);
            case 2 -> Component.translatable("gui.albionmastery.leaderboard.badge_2", label);
            case 3 -> Component.translatable("gui.albionmastery.leaderboard.badge_3", label);
            default -> Component.translatable("gui.albionmastery.leaderboard.badge_top10", label);
        };
    }

    // 给「查看他人罗盘」的标题用：点进全局第一的罗盘，标题上要写着全局第一
    @Nullable
    public Component badgeOf(UUID uuid) {
        int rank = rankOf(uuid);
        if (rank <= 0 || rank > TOP_BADGE_RANK) {
            return null;
        }
        return rankBadgeText(rank);
    }

    public int rankOf(UUID uuid) {
        for (int i = 0; i < this.rows.size(); i++) {
            if (this.rows.get(i).uuid().equals(uuid)) {
                return rankAt(i);
            }
        }
        if (this.selfRow != null && this.selfRow.uuid().equals(uuid)) {
            return this.selfRank;
        }
        return 0;
    }

    // 不用亮底黑字：整套界面都是深底金字，突然一块白底黑字像贴了张标签
    private int drawPlaque(GuiGraphics guiGraphics, Component text, int x, int y, int color, boolean emphasized) {
        int textWidth = (int) Math.ceil(this.font.width(text) * SMALL_SCALE);
        int boxWidth = textWidth + 6;
        int boxHeight = 10;
        guiGraphics.fill(x - 1, y - 1, x + boxWidth + 1, y + boxHeight + 1, 0xFF0A0806);
        guiGraphics.fill(x, y, x + boxWidth, y + boxHeight, MasteryPalette.PANEL_HOVER);
        if (emphasized) {
            guiGraphics.fill(x, y, x + boxWidth, y + boxHeight, RenderUtil.withAlpha(color, 0.22F));
        }
        guiGraphics.fill(x, y, x + boxWidth, y + 1, color);
        guiGraphics.fill(x, y + boxHeight - 1, x + boxWidth, y + boxHeight, RenderUtil.withAlpha(color, 0.6F));
        drawScaled(guiGraphics, text, x + 3, y + 2, SMALL_SCALE, color);
        return x + boxWidth;
    }

    private int plaqueWidth(Component text) {
        return (int) Math.ceil(this.font.width(text) * SMALL_SCALE) + 6;
    }

    private static Component timeAgo(long updatedAt) {
        // Util.getMillis 是游戏内的单调时钟，和服务端发来的墙钟时间不是一回事，这里得用墙钟
        long wall = System.currentTimeMillis();
        long seconds = Math.max(0L, (wall - updatedAt) / 1000L);
        if (updatedAt <= 0L) {
            return Component.translatable("gui.albionmastery.leaderboard.offline");
        }
        if (seconds < 90L) {
            return Component.translatable("gui.albionmastery.leaderboard.time_now");
        }
        long minutes = seconds / 60L;
        if (minutes < 60L) {
            return Component.translatable("gui.albionmastery.leaderboard.time_minutes", minutes);
        }
        long hours = minutes / 60L;
        if (hours < 48L) {
            return Component.translatable("gui.albionmastery.leaderboard.time_hours", hours);
        }
        return Component.translatable("gui.albionmastery.leaderboard.time_days", hours / 24L);
    }

    private static void drawFace(GuiGraphics guiGraphics, LeaderboardRow row, int x, int y) {
        guiGraphics.fill(x - 1, y - 1, x + FACE_SIZE + 1, y + FACE_SIZE + 1, MasteryPalette.NODE_BACKPLATE);
        PlayerFaceRenderer.draw(guiGraphics, PlayerSkins.skinOf(row.uuid(), row.name()), x, y, FACE_SIZE);
    }

    private void drawScrollbar(GuiGraphics guiGraphics, int x, int top, int bottom) {
        int trackHeight = Math.max(8, bottom - top);
        int viewport = viewportHeight();
        int content = contentHeight();
        int thumbHeight = Mth.clamp((int) ((long) trackHeight * viewport / Math.max(1, content)), 12, trackHeight);
        int thumbTop = top + (int) Math.round((trackHeight - thumbHeight)
                * Mth.clamp(this.scroll / Math.max(1.0D, maxScroll()), 0.0D, 1.0D));
        guiGraphics.fill(x, top, x + 2, bottom, 0x30000000 | (MasteryPalette.EDGE & 0xFFFFFF));
        guiGraphics.fill(x, thumbTop, x + 2, thumbTop + thumbHeight, MasteryPalette.GOLD);
    }

    private void drawFooter(GuiGraphics guiGraphics, int mouseX, int mouseY, long now) {
        drawButton(guiGraphics, backButtonX(), footerButtonY(),
                Component.translatable("gui.albionmastery.leaderboard.back"),
                isOn(mouseX, mouseY, backButtonX(), footerButtonY(), BUTTON_WIDTH, BUTTON_HEIGHT), false);

        boolean cooling = now - this.lastListRequestMs < CLIENT_COOLDOWN_MS;
        drawButton(guiGraphics, refreshButtonX(), footerButtonY(),
                Component.translatable("gui.albionmastery.leaderboard.refresh"),
                !cooling && isOn(mouseX, mouseY, refreshButtonX(), footerButtonY(), BUTTON_WIDTH, BUTTON_HEIGHT),
                cooling);

        int textY = footerButtonY() + (BUTTON_HEIGHT - 8) / 2 + 1;
        if (this.notice != null && now < this.noticeUntilMs) {
            guiGraphics.drawCenteredString(this.font, this.notice, this.width / 2, textY, MasteryPalette.WARN);
            return;
        }
        if (this.state == State.READY && !this.activeQuery.isEmpty() && this.matched > this.rows.size()) {
            guiGraphics.drawCenteredString(this.font,
                    Component.translatable("gui.albionmastery.leaderboard.footer_search_more",
                            this.matched, this.rows.size()),
                    this.width / 2, textY, MasteryPalette.TEXT_DIM);
            return;
        }
        if (this.state == State.READY) {
            Component line;
            if (this.selfRank > 0) {
                line = Component.translatable("gui.albionmastery.leaderboard.footer_rank",
                        this.selfRank, this.total);
            } else {
                line = Component.translatable(this.shownPeriod.isDelta()
                        ? "gui.albionmastery.leaderboard.footer_unranked_period"
                        : "gui.albionmastery.leaderboard.footer_unranked");
            }
            guiGraphics.drawCenteredString(this.font, line, this.width / 2, textY,
                    this.selfRank > 0 ? MasteryPalette.GOLD : MasteryPalette.TEXT_DIM);
        }
    }

    private void drawFramedBox(GuiGraphics guiGraphics, int x, int y, int w, int h, int fill, int border) {
        guiGraphics.fill(x, y, x + w, y + h, fill);
        guiGraphics.fill(x, y, x + w, y + 1, border);
        guiGraphics.fill(x, y + h - 1, x + w, y + h, border);
        guiGraphics.fill(x, y, x + 1, y + h, border);
        guiGraphics.fill(x + w - 1, y, x + w, y + h, border);
    }

    private void drawButton(GuiGraphics guiGraphics, int x, int y, Component label, boolean hover, boolean disabled) {
        int fill = hover ? MasteryPalette.withAlpha(MasteryPalette.PANEL_HOVER, 0xF0) : MasteryPalette.withAlpha(MasteryPalette.PANEL, 0xC0);
        int border = disabled ? MasteryPalette.GOLD_DARK : (hover ? MasteryPalette.GOLD : MasteryPalette.GOLD_DARK);
        drawFramedBox(guiGraphics, x, y, BUTTON_WIDTH, BUTTON_HEIGHT, fill, border);
        guiGraphics.drawCenteredString(this.font, label, x + BUTTON_WIDTH / 2, y + (BUTTON_HEIGHT - 8) / 2 + 1,
                disabled ? MasteryPalette.TEXT_DIM : (hover ? MasteryPalette.GOLD_BRIGHT : MasteryPalette.TEXT));
    }

    private void drawScaled(GuiGraphics guiGraphics, Component text, int x, int y, float scale, int color) {
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x, y, 0.0F);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        guiGraphics.drawString(this.font, text, 0, 0, color, false);
        guiGraphics.pose().popPose();
    }

    private String trimToWidth(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        return this.font.plainSubstrByWidth(text, Math.max(4, maxWidth - this.font.width(".."))) + "..";
    }

    private boolean isSelf(LeaderboardRow row) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null && minecraft.player.getUUID().equals(row.uuid());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean onSearch = isOn(mouseX, mouseY, searchLeft(), searchTop(), searchWidth(), SEARCH_HEIGHT);
        if (this.searchBox != null) {
            if (!onSearch && this.searchBox.isFocused()) {
                this.searchBox.setFocused(false);
                setFocused(null);
            }
            if (onSearch) {
                if (!this.searchBox.getValue().isEmpty() && mouseX >= searchClearLeft()) {
                    // 清空就是回到整张榜，不用等防抖
                    this.searchBox.setValue("");
                    submitSearch();
                    return true;
                }
                // 整个外框都算搜索框，别让玩家瞄那一行 8 像素高的字
                setFocused(this.searchBox);
                this.searchBox.mouseClicked(mouseX, mouseY, button);
                return true;
            }
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != 0) {
            return false;
        }
        if (isOn(mouseX, mouseY, backButtonX(), footerButtonY(), BUTTON_WIDTH, BUTTON_HEIGHT)) {
            onClose();
            return true;
        }
        if (isOn(mouseX, mouseY, refreshButtonX(), footerButtonY(), BUTTON_WIDTH, BUTTON_HEIGHT)) {
            requestList(this.period, this.sort);
            return true;
        }
        if (this.periodsEnabled) {
            LeaderboardPeriod[] periods = LeaderboardPeriod.values();
            int[][] periodBounds = tabBounds(periodLabels());
            for (int i = 0; i < periods.length; i++) {
                if (isOn(mouseX, mouseY, periodBounds[i][0], PERIOD_TABS_TOP,
                        periodBounds[i][1] - periodBounds[i][0], TAB_HEIGHT)) {
                    if (periods[i] != this.period) {
                        // 先把按钮切过去，回包再把数据换掉；等待期间旧数据照常显示
                        LeaderboardPeriod before = this.period;
                        this.period = periods[i];
                        this.sort = carrySort(this.sort, before, this.period);
                        this.scroll = 0.0D;
                        requestList(this.period, this.sort);
                    }
                    return true;
                }
            }
        }
        List<LeaderboardSort> sorts = visibleSorts();
        int[][] sortBounds = tabBounds(sortLabels());
        int sortTop = sortTabsTop();
        for (int i = 0; i < sorts.size(); i++) {
            if (isOn(mouseX, mouseY, sortBounds[i][0], sortTop,
                    sortBounds[i][1] - sortBounds[i][0], TAB_HEIGHT)) {
                if (sorts.get(i) != this.sort) {
                    this.sort = sorts.get(i);
                    this.scroll = 0.0D;
                    requestList(this.period, this.sort);
                }
                return true;
            }
        }
        LeaderboardRow hit = rowAt(mouseX, mouseY);
        if (hit != null) {
            requestPlayer(hit);
            return true;
        }
        return false;
    }

    @Nullable
    private LeaderboardRow rowAt(double mouseX, double mouseY) {
        if (this.state != State.READY || mouseX < listLeft() || mouseX >= listRight()) {
            return null;
        }
        if (hasStickySelf() && this.selfRow != null
                && mouseY >= listBottom() - ROW_HEIGHT && mouseY < listBottom()) {
            return this.selfRow;
        }
        int top = listTop();
        if (mouseY < top || mouseY >= scrollBottom()) {
            return null;
        }
        int index = (int) ((mouseY - top + this.scroll) / ROW_HEIGHT);
        return index >= 0 && index < this.rows.size() ? this.rows.get(index) : null;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double delta) {
        if (this.state == State.READY) {
            this.scroll = Mth.clamp(this.scroll - delta * SCROLL_STEP, 0.0D, maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean typing = this.searchBox != null && this.searchBox.isFocused();
        if (typing) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                submitSearch();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                this.searchBox.setFocused(false);
                setFocused(null);
                return true;
            }
            if (this.searchBox.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
        } else if (this.searchBox != null && keyCode == GLFW.GLFW_KEY_F && Screen.hasControlDown()) {
            setFocused(this.searchBox);
            return true;
        }
        if (!typing && KeyBindings.OPEN_MASTERY.matches(keyCode, scanCode)) {
            // 按开界面那个键是「我不看了」，整叠界面一起关
            Minecraft.getInstance().setScreen(null);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (this.searchBox != null && this.searchBox.isFocused()) {
            return this.searchBox.charTyped(codePoint, modifiers);
        }
        return super.charTyped(codePoint, modifiers);
    }

    private enum State {
        LOADING,
        READY,
        EMPTY,
        DISABLED,
        TIMEOUT
    }
}
