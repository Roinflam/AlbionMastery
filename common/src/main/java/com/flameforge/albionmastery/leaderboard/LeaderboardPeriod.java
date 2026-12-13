package com.flameforge.albionmastery.leaderboard;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.WeekFields;
import java.util.Locale;

// 每条基线都记着自己属于哪一期，期号对不上就是进了新的一期，基线要重打
// 期号按服务端的系统时区算，周按 ISO 规则（周一开始）
public enum LeaderboardPeriod {

    ALL("gui.albionmastery.leaderboard.period_all", "gui.albionmastery.leaderboard.period_label_all", null),

    DAY("gui.albionmastery.leaderboard.period_day", "gui.albionmastery.leaderboard.period_label_day", "D"),

    WEEK("gui.albionmastery.leaderboard.period_week", "gui.albionmastery.leaderboard.period_label_week", "W"),

    MONTH("gui.albionmastery.leaderboard.period_month", "gui.albionmastery.leaderboard.period_label_month", "M");

    private final String nameKey;

    private final String labelKey;

    private final String nbtKey;

    LeaderboardPeriod(String nameKey, String labelKey, String nbtKey) {
        this.nameKey = nameKey;
        this.labelKey = labelKey;
        this.nbtKey = nbtKey;
    }

    public String nameKey() {
        return this.nameKey;
    }

    public String labelKey() {
        return this.labelKey;
    }

    public String nbtKey() {
        return this.nbtKey;
    }

    public boolean isDelta() {
        return this != ALL;
    }

    public String currentKey() {
        ZoneId zone = ZoneId.systemDefault();
        return switch (this) {
            case ALL -> "";
            case DAY -> LocalDate.now(zone).toString();
            case WEEK -> {
                LocalDate today = LocalDate.now(zone);
                // 按周所属的年份算，免得跨年那一周前后两天分到两期
                yield today.get(WeekFields.ISO.weekBasedYear()) + "-W"
                        + today.get(WeekFields.ISO.weekOfWeekBasedYear());
            }
            case MONTH -> YearMonth.now(zone).toString();
        };
    }

    // 给存档文件和指令输出看的：周号「2026-W44」光看认不出是哪几天
    public String describeKey(String key) {
        try {
            return switch (this) {
                case ALL -> key;
                case DAY -> key;
                case WEEK -> {
                    int split = key.indexOf("-W");
                    int year = Integer.parseInt(key.substring(0, split));
                    int week = Integer.parseInt(key.substring(split + 2));
                    // 1 月 4 日一定落在当年的第 1 周（ISO 规则），从它推到目标周的周一
                    LocalDate monday = LocalDate.of(year, 1, 4)
                            .with(WeekFields.ISO.weekOfWeekBasedYear(), week)
                            .with(DayOfWeek.MONDAY);
                    yield monday + " ~ " + monday.plusDays(6);
                }
                case MONTH -> {
                    YearMonth month = YearMonth.parse(key);
                    yield month.atDay(1) + " ~ " + month.atEndOfMonth();
                }
            };
        } catch (RuntimeException exception) {
            return key;
        }
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    // 序号来自网络包，非法时回落到总榜
    public static LeaderboardPeriod byOrdinal(int ordinal) {
        LeaderboardPeriod[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return ALL;
        }
        return values[ordinal];
    }
}
