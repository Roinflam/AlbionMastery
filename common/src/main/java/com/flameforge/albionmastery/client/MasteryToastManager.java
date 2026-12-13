package com.flameforge.albionmastery.client;

import com.flameforge.albionmastery.client.rank.RankCeremony;
import com.flameforge.albionmastery.client.screen.MasteryPalette;
import com.flameforge.albionmastery.config.MasteryConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

// 段位晋升动画（RankCeremony）也在屏幕上方居中，播放期间横幅给它让位：新的先不上屏；刚弹出还没看清的撤回队列，动画放完再上（不重复响提示音）；
// 已经停留了一阵的直接进退出段。
public final class MasteryToastManager {

    private static final int MAX_VISIBLE = 3;

    private static final float ENTER_MS = 260.0F;

    private static final float HOLD_MS = 2000.0F;

    private static final float EXIT_MS = 380.0F;

    private static final float SWEEP_MS = 620.0F;

    private static final int BANNER_HEIGHT = 30;

    private static final int ROW_GAP = 4;

    private static final int TOP_MARGIN = 12;

    // 横幅只活两秒多，轮换得比节点上快一些才看得到变化
    private static final long ICON_CYCLE_MS = 520L;

    private static final int MAX_ICONS = 8;

    private static final List<Toast> ACTIVE = new ArrayList<>();

    private static final List<Pending> PENDING = new ArrayList<>();

    private static final int MAX_PENDING = 9;

    private static long sequence = 0L;

    private MasteryToastManager() {
    }

    // 先进等待队列按优先级排好，屏幕有空位再放：一次击杀把一整本书的法术都升了级也不会满屏乱飞、不会把重要的挤掉。
    // 队列满了丢优先级最低的，内圈升一级本来就是好几件武器升级的结果，少看一条不影响。
    public static void push(int priority, Component title, Component tier, int oldLevel, int newLevel,
                            List<ItemStack> icons) {
        boolean down = newLevel < oldLevel;
        List<ItemStack> usable = new ArrayList<>();
        if (icons != null) {
            for (ItemStack stack : icons) {
                if (stack != null && !stack.isEmpty()) {
                    usable.add(stack);
                    if (usable.size() >= MAX_ICONS) {
                        break;
                    }
                }
            }
        }
        double study = ClientMasteryCache.data().getStudyMultiplier();
        Pending pending = new Pending(priority, sequence++, title, tier, oldLevel, newLevel,
                List.copyOf(usable), down, study, null, null, "", false);

        int insertAt = PENDING.size();
        for (int index = 0; index < PENDING.size(); index++) {
            if (PENDING.get(index).priority() > priority) {
                insertAt = index;
                break;
            }
        }
        PENDING.add(insertAt, pending);
        while (PENDING.size() > MAX_PENDING) {
            PENDING.remove(PENDING.size() - 1);
        }
    }

    // 优先级排在所有升级提示前面：这种事一天没几次，来了就该第一个看到
    public static void pushRank(Component title, Component detail, UUID face, String faceName, boolean self) {
        Pending pending = new Pending(-1, sequence++, title, Component.empty(), 0, 0, List.of(),
                false, 1.0D, detail, face, faceName, false);
        PENDING.add(0, pending);
        while (PENDING.size() > MAX_PENDING) {
            PENDING.remove(PENDING.size() - 1);
        }
        if (self && MasteryConfig.CLIENT.levelUpSound.get()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null) {
                minecraft.player.playSound(SoundEvents.PLAYER_LEVELUP, 0.6F, 1.0F);
            }
        }
    }

    public static void pushNotice(Component title, Component detail, List<ItemStack> icons) {
        List<ItemStack> usable = new ArrayList<>();
        if (icons != null) {
            for (ItemStack stack : icons) {
                if (stack != null && !stack.isEmpty()) {
                    usable.add(stack);
                    if (usable.size() >= MAX_ICONS) {
                        break;
                    }
                }
            }
        }
        insertPending(new Pending(1, sequence++, title, Component.empty(), 0, 0, List.copyOf(usable),
                false, 1.0D, detail, null, "", false));
    }

    private static void activatePending(long now) {
        while (ACTIVE.size() < MAX_VISIBLE && !PENDING.isEmpty()) {
            Pending pending = PENDING.remove(0);
            ACTIVE.add(new Toast(pending.priority(), pending.sequence(), pending.title(), pending.tier(),
                    pending.oldLevel(), pending.newLevel(), pending.icons(), now, pending.down(), pending.study(),
                    pending.detail(), pending.face(), pending.faceName()));
            // 给晋升动画让过位、撤回来重新上屏的，第一次上屏时已经响过了
            if (!pending.announced() && MasteryConfig.CLIENT.levelUpSound.get()) {
                Minecraft minecraft = Minecraft.getInstance();
                if (minecraft.player != null) {
                    // 音量压得很低，做成一声轻微的「叮」，不打断正在进行的战斗。
                    // 降级用低音调，不看屏幕也能听出方向不对
                    minecraft.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP,
                            0.3F, pending.down() ? 0.7F : 1.7F);
                }
            }
        }
    }

    private static void yieldToCeremony(long now) {
        for (int index = ACTIVE.size() - 1; index >= 0; index--) {
            Toast toast = ACTIVE.get(index);
            long elapsed = now - toast.bornAt();
            if (elapsed < ENTER_MS) {
                ACTIVE.remove(index);
                insertPending(toast.requeue());
            } else if (elapsed < ENTER_MS + HOLD_MS) {
                ACTIVE.set(index, toast.exitingFrom(now));
            }
        }
    }

    private static void insertPending(Pending pending) {
        int insertAt = PENDING.size();
        for (int index = 0; index < PENDING.size(); index++) {
            Pending other = PENDING.get(index);
            if (other.priority() > pending.priority()
                    || (other.priority() == pending.priority() && other.sequence() > pending.sequence())) {
                insertAt = index;
                break;
            }
        }
        PENDING.add(insertAt, pending);
        while (PENDING.size() > MAX_PENDING) {
            PENDING.remove(PENDING.size() - 1);
        }
    }

    public static void clear() {
        ACTIVE.clear();
        PENDING.clear();
    }

    public static void render(GuiGraphics guiGraphics) {
        long now = Util.getMillis();
        float total = ENTER_MS + HOLD_MS + EXIT_MS;
        ACTIVE.removeIf(toast -> now - toast.bornAt >= total);
        if (RankCeremony.isActive()) {
            yieldToCeremony(now);
        } else {
            activatePending(now);
        }
        if (ACTIVE.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        int index = 0;
        for (Toast toast : ACTIVE) {
            draw(guiGraphics, minecraft, toast, now - toast.bornAt, index);
            index++;
        }
    }

    private static void draw(GuiGraphics guiGraphics, Minecraft minecraft,
                             Toast toast, float elapsed, int index) {
        float alpha;
        float scale;
        float slide;
        if (elapsed < ENTER_MS) {
            float t = elapsed / ENTER_MS;
            float inv = t - 1.0F;
            float eased = 1.0F + inv * inv * (2.2F * inv + 1.2F);
            alpha = Math.min(1.0F, t * 1.6F);
            scale = 0.75F + 0.25F * eased;
            slide = (1.0F - eased) * -16.0F;
        } else if (elapsed < ENTER_MS + HOLD_MS) {
            alpha = 1.0F;
            scale = 1.0F;
            slide = 0.0F;
        } else {
            float t = (elapsed - ENTER_MS - HOLD_MS) / EXIT_MS;
            alpha = 1.0F - t;
            scale = 1.0F - 0.12F * t;
            slide = t * -12.0F;
        }
        alpha = Mth.clamp(alpha, 0.0F, 1.0F);
        if (alpha <= 0.01F) {
            return;
        }

        String name = toast.title.getString();
        String detail = toast.detail != null
                ? toast.detail.getString()
                : toast.tier.getString() + "  Lv." + toast.oldLevel + " → " + toast.newLevel;
        int textWidth = Math.max(minecraft.font.width(name), minecraft.font.width(detail));
        ItemStack icon = toast.iconAt(elapsed);
        boolean hasIcon = !icon.isEmpty() || toast.face != null;
        int badgeRoom = toast.hasStudyBadge()
                ? minecraft.font.width("\u00D7" + toast.studyText()) + 12 : 0;
        int width = 10 + (hasIcon ? 24 : 0) + textWidth + 12 + badgeRoom;

        int centerX = guiGraphics.guiWidth() / 2;
        int top = TOP_MARGIN + index * (BANNER_HEIGHT + ROW_GAP);

        guiGraphics.pose().pushPose();
        // 抬高一层，压在准星与物品栏之上
        guiGraphics.pose().translate(0.0F, 0.0F, 200.0F);
        // 以横幅中心为原点做缩放，弹出时才是从中间胀开而不是从左上角
        guiGraphics.pose().translate(centerX, top + BANNER_HEIGHT / 2.0F + slide, 0.0F);
        guiGraphics.pose().scale(scale, scale, 1.0F);
        guiGraphics.pose().translate(-width / 2.0F, -BANNER_HEIGHT / 2.0F, 0.0F);

        // 降级整条横幅换成橙色系：升级和降级长得一样的话，扫一眼分不出好事坏事
        int accent = toast.down() ? MasteryPalette.WARN : MasteryPalette.GOLD;
        int accentBright = toast.down() ? MasteryPalette.WARN : MasteryPalette.GOLD_BRIGHT;
        int back = alphaOf(MasteryPalette.PANEL, alpha * 0.94F);
        int gold = alphaOf(accent, alpha);
        int goldDark = alphaOf(toast.down() ? 0xFF5A3316 : MasteryPalette.GOLD_DARK, alpha);

        guiGraphics.fill(0, 0, width, BANNER_HEIGHT, back);

        float pulse = elapsed > ENTER_MS
                ? 0.75F + 0.25F * (float) Math.sin((elapsed - ENTER_MS) / 260.0D) : 1.0F;
        int borderTop = alphaOf(accentBright, alpha * pulse);
        guiGraphics.fill(0, 0, width, 1, borderTop);
        guiGraphics.fill(0, BANNER_HEIGHT - 1, width, BANNER_HEIGHT, goldDark);
        guiGraphics.fill(0, 0, 1, BANNER_HEIGHT, goldDark);
        guiGraphics.fill(width - 1, 0, width, BANNER_HEIGHT, goldDark);
        guiGraphics.fill(0, 0, 2, BANNER_HEIGHT, gold);

        drawSweep(guiGraphics, elapsed, width, alpha, accentBright);

        int textX = 10;
        if (toast.face != null) {
            PlayerFaceRenderer.draw(guiGraphics, PlayerSkins.skinOf(toast.face, toast.faceName),
                    8, (BANNER_HEIGHT - 16) / 2, 16);
            textX = 34;
        } else if (hasIcon) {
            guiGraphics.renderItem(icon, 8, (BANNER_HEIGHT - 16) / 2);
            textX = 34;
        }
        guiGraphics.drawString(minecraft.font, name, textX, 6,
                alphaOf(accentBright, alpha), false);
        guiGraphics.drawString(minecraft.font, detail, textX, 17,
                alphaOf(MasteryPalette.TEXT_DIM, alpha), false);
        if (toast.hasStudyBadge()) {
            String badge = "\u00D7" + toast.studyText();
            int badgeWidth = minecraft.font.width(badge);
            int badgeX = width - badgeWidth - 6;
            guiGraphics.fill(badgeX - 3, 4, width - 3, 15,
                    alphaOf(toast.study() > 1.0D ? MasteryPalette.GOLD_DARK : 0xFF5A3316, alpha));
            guiGraphics.drawString(minecraft.font, badge, badgeX, 6,
                    alphaOf(MasteryPalette.GOLD_BRIGHT, alpha), false);
        }

        guiGraphics.pose().popPose();
    }

    private static void drawSweep(GuiGraphics guiGraphics, float elapsed, int width, float alpha,
                                  int color) {
        if (elapsed > SWEEP_MS) {
            return;
        }
        float progress = elapsed / SWEEP_MS;
        float head = -20.0F + progress * (width + 40.0F);
        for (int i = 0; i < 10; i++) {
            float x = head - i * 2.0F;
            if (x < 1.0F || x > width - 1.0F) {
                continue;
            }
            float fade = (1.0F - i / 10.0F) * (1.0F - progress) * 0.55F * alpha;
            guiGraphics.fill((int) x, 1, (int) x + 2, BANNER_HEIGHT - 1, alphaOf(color, fade));
        }
    }

    private static int alphaOf(int argb, float alpha) {
        int a = (int) (255.0F * Mth.clamp(alpha, 0.0F, 1.0F));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    private record Pending(int priority, long sequence, Component title, Component tier,
                           int oldLevel, int newLevel, List<ItemStack> icons,
                           boolean down, double study, @Nullable Component detail,
                           @Nullable UUID face, String faceName, boolean announced) {
    }

    private record Toast(int priority, long sequence, Component title, Component tier, int oldLevel, int newLevel,
                         List<ItemStack> icons, long bornAt, boolean down, double study,
                         @Nullable Component detail, @Nullable UUID face, String faceName) {

        Pending requeue() {
            return new Pending(this.priority, this.sequence, this.title, this.tier, this.oldLevel, this.newLevel,
                    this.icons, this.down, this.study, this.detail, this.face, this.faceName, true);
        }

        Toast exitingFrom(long now) {
            return new Toast(this.priority, this.sequence, this.title, this.tier, this.oldLevel, this.newLevel,
                    this.icons, now - (long) (ENTER_MS + HOLD_MS), this.down, this.study, this.detail,
                    this.face, this.faceName);
        }

        boolean hasStudyBadge() {
            return Math.abs(this.study - 1.0D) > 1.0E-6D;
        }

        String studyText() {
            if (this.study == Math.rint(this.study)) {
                return String.valueOf((long) this.study);
            }
            return String.format(Locale.ROOT, "%.2f", this.study)
                    .replaceAll("0+$", "").replaceAll("\\.$", "");
        }

        ItemStack iconAt(float elapsed) {
            if (this.icons.isEmpty()) {
                return ItemStack.EMPTY;
            }
            int index = (int) ((long) (elapsed / ICON_CYCLE_MS) % this.icons.size());
            return this.icons.get(index);
        }
    }
}
