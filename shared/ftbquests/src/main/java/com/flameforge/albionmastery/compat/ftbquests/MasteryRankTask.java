package com.flameforge.albionmastery.compat.ftbquests;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.api.MasteryRankApi;
import com.flameforge.albionmastery.mastery.rank.MasteryRank;
import com.flameforge.albionmastery.mastery.rank.MasteryRankTracker;
import dev.architectury.hooks.level.entity.PlayerHooks;
import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftblibrary.config.NameMap;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.ui.Button;
import dev.ftb.mods.ftblibrary.util.TooltipList;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.Task;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

import com.flameforge.albionmastery.AMIds;
// = / ≤ / < 没有进度条，FTB 的任务完成后不撤销，所以意思是「某次检查时满足过」：段位 = 0 的新人一进服就完成，之后升段也还是完成
// 段位读最近一次同步算好的值，没同步过才现算；进度按队伍算，队里任意一人满足就整队完成
public final class MasteryRankTask extends Task {

    public static final ResourceLocation TYPE_ID = AMIds.of("mastery_rank");

    // 18 = 黄金苍鹰，金色徽章在添加任务的列表里最好认
    static final int TYPE_ICON_RANK = 18;

    private static final int AUTO_SUBMIT_INTERVAL = 100;

    private static final String LANG = "ftbquests.task.albionmastery.mastery_rank";

    static TaskType type;

    // 专用服务端上一直是 null；任务界面的那几个方法只在客户端被调
    private static RankTaskClientView clientView;

    public enum Metric {
        /** 段位：0 = 无等级，1~30 = 启蒙者 … 至崇宗师，31 起是传奇 1、传奇 2 …… */
        RANK("rank"),
        RANK_XP("rank_xp");

        private final String id;

        Metric(String id) {
            this.id = id;
        }

        // 任务文件和网络包里用的 ID，写进存档了，不能改
        public String id() {
            return id;
        }
    }

    public enum Comparison {
        GE("ge", "≥"),
        GT("gt", ">"),
        EQ("eq", "="),
        LE("le", "≤"),
        LT("lt", "<");

        private final String id;
        private final String symbol;

        Comparison(String id, String symbol) {
            this.id = id;
            this.symbol = symbol;
        }

        // 任务文件和网络包里用的 ID，写进存档了，不能改
        public String id() {
            return id;
        }

        public String symbol() {
            return symbol;
        }

        public boolean test(long actual, long target) {
            return switch (this) {
                case GE -> actual >= target;
                case GT -> actual > target;
                case EQ -> actual == target;
                case LE -> actual <= target;
                case LT -> actual < target;
            };
        }

        public boolean counting() {
            return this == GE || this == GT;
        }
    }

    private static final NameMap<Metric> METRICS = NameMap.of(Metric.RANK, Metric.values())
            .id(Metric::id)
            .baseNameKey(LANG + ".metric")
            .create();

    private static final NameMap<Comparison> COMPARISONS = NameMap.of(Comparison.GE, Comparison.values())
            .id(Comparison::id)
            .baseNameKey(LANG + ".comparison")
            .create();

    private Metric metric = Metric.RANK;
    private Comparison comparison = Comparison.GE;
    private long value = 1L;

    public MasteryRankTask(long id, Quest quest) {
        super(id, quest);
    }

    @Override
    public TaskType getType() {
        return type;
    }

    // 段位超过上限的按上限算：编辑界面里两种指标共用一个数值框，切换指标时没法跟着改范围，只能在这里夹
    private long target() {
        long target = Math.max(0L, value);
        return metric == Metric.RANK ? Math.min(target, MasteryRank.MAX_RANK) : target;
    }

    // 至少为 1：FTB 把进度 0 当作「未开始」，满进度为 0 的任务永远不会被标为完成
    @Override
    public long getMaxProgress() {
        long target = target();
        return switch (comparison) {
            case GE -> Math.max(1L, target);
            case GT -> target == Long.MAX_VALUE ? Long.MAX_VALUE : Math.max(1L, target + 1L);
            default -> 1L;
        };
    }

    @Override
    public boolean checkOnLogin() {
        return true;
    }

    @Override
    public int autoSubmitOnPlayerTick() {
        return AUTO_SUBMIT_INTERVAL;
    }

    @Override
    public void submitTask(TeamData teamData, ServerPlayer player, ItemStack craftedItem) {
        if (teamData.isCompleted(this) || !checkTaskSequence(teamData) || PlayerHooks.isFake(player)) {
            return;
        }
        long rankXp = rankXpOf(player);
        long actual = metric == Metric.RANK ? MasteryRank.rankFor(rankXp) : rankXp;
        long max = getMaxProgress();
        long current = teamData.getProgress(this);
        if (comparison.test(actual, target())) {
            // 已存进度可能是改任务之前留下的（换了指标、调低了数值、改成 = / ≤ / <），会等于甚至超过新的满进度，
            // 不能再按只增不减比：不等于满进度就写一次，setProgress 会把超出的夹回满进度并标记完成
            if (current != max) {
                teamData.setProgress(this, max);
            } else if (!teamData.isLocked() && teamData.areDependenciesComplete(getQuest())) {
                // 正好等于新的满进度（≥ 10 已存 5，改成 ≥ 5）：setProgress 见值没变直接返回，
                // 照 FTB 登录时补标满进度任务的做法直接标完成
                teamData.markTaskCompleted(this);
            }
            return;
        }
        long progress = comparison.counting() ? Math.max(0L, Math.min(actual, max - 1L)) : 0L;
        // 只增不减：段位经验正常只涨不跌；队里段位低的人来检查、管理员清空数据，都不把已有进度拉回去
        if (progress > current) {
            teamData.setProgress(this, progress);
        }
    }

    // 先用最近一次同步时算好的值，这次上线还没同步过（FTB 的登录检查排在本模组前面）才现算：兜底检查每 5 秒对每个未完成的任务各来一次，现算要把全部武器的等级重算一遍
    // 缓存最多落后一个同步间隔，段位经验一变，同步后会立刻重查
    private static long rankXpOf(ServerPlayer player) {
        Long cached = MasteryRankTracker.cachedRankXp(player.getUUID());
        return cached != null ? cached : MasteryRankApi.getRankXp(player);
    }

    @Override
    public void writeData(CompoundTag nbt, HolderLookup.Provider provider) {
        super.writeData(nbt, provider);
        nbt.putString("metric", metric.id());
        nbt.putString("comparison", comparison.id());
        nbt.putLong("value", value);
    }

    @Override
    public void readData(CompoundTag nbt, HolderLookup.Provider provider) {
        super.readData(nbt, provider);
        // 认不出的 ID（手写写错、以后删掉的选项）退回默认值
        metric = METRICS.get(nbt.getString("metric"));
        comparison = COMPARISONS.get(nbt.getString("comparison"));
        value = nbt.contains("value", Tag.TAG_ANY_NUMERIC) ? Math.max(0L, nbt.getLong("value")) : 1L;
    }

    @Override
    public void writeNetData(RegistryFriendlyByteBuf buffer) {
        super.writeNetData(buffer);
        // 枚举按 ID 字符串传，不按下标：两端版本对不上时认不出的值退回默认，不会把后面的字段读串
        buffer.writeUtf(metric.id());
        buffer.writeUtf(comparison.id());
        buffer.writeVarLong(value);
    }

    @Override
    public void readNetData(RegistryFriendlyByteBuf buffer) {
        super.readNetData(buffer);
        metric = METRICS.get(buffer.readUtf());
        comparison = COMPARISONS.get(buffer.readUtf());
        value = Math.max(0L, buffer.readVarLong());
    }

    @Override
    public void fillConfigGroup(ConfigGroup config) {
        super.fillConfigGroup(config);
        config.addEnum("metric", metric, v -> metric = v, METRICS);
        config.addEnum("comparison", comparison, v -> comparison = v, COMPARISONS);
        // 只限下界，上界见 target()
        config.addLong("value", value, v -> value = v, 1L, 0L, Long.MAX_VALUE);
    }

    @Override
    public Component getAltTitle() {
        long target = target();
        if (metric == Metric.RANK) {
            return Component.translatable(LANG + ".title.rank",
                    comparison.symbol(), MasteryRank.name((int) target), Long.toString(target));
        }
        return Component.translatable(LANG + ".title.rank_xp", comparison.symbol(), formatNumber(target));
    }

    @Override
    public Icon getAltIcon() {
        long target = target();
        RankTaskClientView view = clientView;
        if (view == null) {
            return super.getAltIcon();
        }
        return view.emblem(metric == Metric.RANK ? (int) target : MasteryRank.rankFor(target));
    }

    @Override
    public void addMouseOverText(TooltipList list, TeamData teamData) {
        super.addMouseOverText(list, teamData);
        long target = target();
        list.blankLine();
        if (metric == Metric.RANK) {
            int rank = (int) target;
            list.add(Component.translatable(LANG + ".hover.rank_needs",
                    MasteryRank.name(rank), formatNumber(MasteryRank.xpForRank(rank))).withStyle(ChatFormatting.GRAY));
        } else {
            list.add(Component.translatable(LANG + ".hover.xp_reaches",
                    formatNumber(target), MasteryRank.name(MasteryRank.rankFor(target))).withStyle(ChatFormatting.GRAY));
            addRankXpWarnings(list, target);
        }
        RankTaskClientView view = clientView;
        if (view == null) {
            return;
        }
        int selfRank = view.selfRank();
        list.add(Component.translatable(LANG + ".hover.self_rank",
                MasteryRank.name(selfRank), Integer.toString(selfRank)).withStyle(ChatFormatting.YELLOW));
        list.add(Component.translatable(LANG + ".hover.self_rank_xp",
                formatNumber(view.selfRankXp())).withStyle(ChatFormatting.YELLOW));
        list.add(Component.translatable(LANG + ".hover.click_open").withStyle(ChatFormatting.DARK_GRAY));
    }

    // 这个任务靠定时检查自动提交，FTB 默认的点击（手动提交）对它什么都不做，按钮空着不如拿来跳转
    // 已完成、还没解锁的任务点了也照样打开，看段位不需要条件
    @Override
    public void onButtonClicked(Button button, boolean canClick) {
        RankTaskClientView view = clientView;
        if (view == null) {
            super.onButtonClicked(button, canClick);
            return;
        }
        button.playClickSound();
        view.openMasteryScreen();
    }

    // 段位经验永远是每级段位经验的整数倍，同步又会把一段时间里的升级合成一批，一次涨好几级的量；「=」只在检查那一刻比一次，
    // 跨过去就再也等不到，任务永远完成不了。只在编辑模式下显示：做任务的玩家看到建议也改不了
    private void addRankXpWarnings(TooltipList list, long target) {
        RankTaskClientView view = clientView;
        if (view == null || !view.canEdit()) {
            return;
        }
        boolean exact = comparison == Comparison.EQ;
        int perLevel = Math.max(1, view.xpPerLevel());
        if (target % perLevel != 0) {
            // ≥ / > / ≤ / < 只是实际门槛落到相邻的整数倍上，不影响完成，灰字提一句；= 就是永远达不到
            list.add(Component.translatable(LANG + ".hover.warn_not_multiple", formatNumber(perLevel))
                    .withStyle(exact ? ChatFormatting.RED : ChatFormatting.GRAY));
        }
        if (exact) {
            list.add(Component.translatable(LANG + ".hover.warn_eq").withStyle(ChatFormatting.RED));
        }
    }

    public static void setClientView(RankTaskClientView view) {
        clientView = view;
    }

    static Icon typeIcon() {
        RankTaskClientView view = clientView;
        return view != null ? view.emblem(TYPE_ICON_RANK) : Icon.empty();
    }

    private static String formatNumber(long number) {
        return String.format(Locale.ROOT, "%,d", number);
    }
}
