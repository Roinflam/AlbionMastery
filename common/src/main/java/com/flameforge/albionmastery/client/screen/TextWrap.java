package com.flameforge.albionmastery.client.screen;

import net.minecraft.client.gui.Font;

import java.util.ArrayList;
import java.util.List;

// 原版的折行对中文是数着字数一刀切，逗号句号会被甩到行首；这里按避头尾处理。
// 英文照样按单词断。
public final class TextWrap {

    private static final String NO_LINE_START = "，。、；：？！）］｝〕〉》」』】·…—～％,.;:?!)]}%>’”";

    private static final String NO_LINE_END = "（［｛〔〈《「『【([{<‘“";

    private static final int MAX_SHIFT = 4;

    private static final int SOFT_SHIFT = 6;

    private TextWrap() {
    }

    public static List<String> wrap(Font font, String text, int width) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            out.add("");
            return out;
        }
        if (width <= 0) {
            out.add(text);
            return out;
        }
        for (String paragraph : text.split("\n", -1)) {
            wrapParagraph(font, paragraph, width, out);
        }
        return out;
    }

    private static void wrapParagraph(Font font, String paragraph, int width, List<String> out) {
        if (paragraph.isEmpty()) {
            out.add("");
            return;
        }
        int start = 0;
        while (start < paragraph.length()) {
            String rest = paragraph.substring(start);
            String fit = font.plainSubstrByWidth(rest, width);
            if (fit.length() >= rest.length()) {
                out.add(rest);
                return;
            }
            // 至少切一个字：宽度小到一个字都放不下时也要往前走，否则会死循环
            int end = start + Math.max(1, fit.length());
            end = avoidWordBreak(paragraph, start, end);
            int beforePunct = end;
            end = avoidBadBreak(paragraph, start, end);
            if (end != beforePunct && insideWord(paragraph, end)) {
                // 为了避开标点往回退，退进了一个英文词里（「free.」退成「fre / e.」）：整词带下去，
                // 这一行只剩半个词放不下时宁可让标点落在行首
                int word = wordStart(paragraph, start, end);
                end = word > start ? word : beforePunct;
            }
            end = avoidOrphan(paragraph, start, end);
            end = preferSoftBreak(paragraph, start, end);

            String line = stripTrailingSpaces(paragraph.substring(start, end));
            if (line.endsWith(" ·")) {
                line = stripTrailingSpaces(line.substring(0, line.length() - 1));
            }
            out.add(line);
            start = end;
            while (start < paragraph.length() && paragraph.charAt(start) == ' ') {
                start++;
            }
        }
    }

    // 中文没有词界，硬切常把一个词拆到两行（「专精属 / 性加成」）；往回几个字内有空格或逗号就改在那里断
    private static int preferSoftBreak(String text, int start, int end) {
        // 下一行会以「标签 数字」里的数字开头（「突破点 / 15」）：把标签一起带下去
        int next = end;
        while (next < text.length() && text.charAt(next) == ' ') {
            next++;
        }
        if (next < text.length() && next > 0 && text.charAt(next - 1) == ' ' && Character.isDigit(text.charAt(next))) {
            int label = Math.min(end, next - 1);
            for (int i = label - 1; i > start + 1 && i >= label - SOFT_SHIFT; i--) {
                if (text.charAt(i - 1) == ' ') {
                    return i;
                }
            }
            return end;
        }
        if (end <= start || end >= text.length() || !isHan(text.charAt(end - 1)) || !isHan(text.charAt(end))) {
            return end;
        }
        for (int i = end - 1; i > start + 1 && i >= end - SOFT_SHIFT; i--) {
            char c = text.charAt(i - 1);
            if (c == '，' || c == '；' || c == '、' || c == '：') {
                return i;
            }
            // 数字两边的空格连着单位或标签（「每 20 秒」「突破点 15」），不在这里断
            if (c == ' ' && !nearNumber(text, i - 1)) {
                return i;
            }
        }
        return end;
    }

    private static boolean nearNumber(String text, int space) {
        char before = space > 0 ? text.charAt(space - 1) : 'x';
        char after = space + 1 < text.length() ? text.charAt(space + 1) : 'x';
        return Character.isDigit(before) || before == '%' || before == '％'
                || Character.isDigit(after) || after == '+' || after == '-' || after == '−';
    }

    private static boolean isHan(char c) {
        return Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN;
    }

    private static int avoidWordBreak(String text, int start, int end) {
        if (!insideWord(text, end)) {
            return end;
        }
        int word = wordStart(text, start, end);
        return word > start ? word : end;
    }

    private static boolean insideWord(String text, int end) {
        return end > 0 && end < text.length() && isWordChar(text.charAt(end - 1)) && isWordChar(text.charAt(end));
    }

    private static int wordStart(String text, int start, int end) {
        int i = end;
        while (i > start && isWordChar(text.charAt(i - 1))) {
            i--;
        }
        return i;
    }

    private static int avoidBadBreak(String text, int start, int end) {
        int shift = 0;
        while (end > start + 1 && shift < MAX_SHIFT && end < text.length()
                && NO_LINE_START.indexOf(text.charAt(end)) >= 0) {
            end--;
            shift++;
        }
        shift = 0;
        while (end > start + 1 && shift < MAX_SHIFT
                && NO_LINE_END.indexOf(text.charAt(end - 1)) >= 0) {
            end--;
            shift++;
        }
        return end;
    }

    private static int avoidOrphan(String text, int start, int end) {
        int rest = text.length() - end;
        if (rest <= 0 || rest > 2 || end - start <= 4 || !isCjk(text.charAt(end - 1))) {
            return end;
        }
        int moved = end - 1;
        while (moved > start + 1 && NO_LINE_START.indexOf(text.charAt(moved)) >= 0) {
            moved--;
        }
        return insideWord(text, moved) ? end : moved;
    }

    private static boolean isWordChar(char c) {
        return c != ' ' && !isCjk(c);
    }

    private static boolean isCjk(char c) {
        return c >= 0x2E80;
    }

    // 行尾空格会让右对齐、居中时看起来偏
    private static String stripTrailingSpaces(String line) {
        int end = line.length();
        while (end > 0 && line.charAt(end - 1) == ' ') {
            end--;
        }
        return line.substring(0, end);
    }
}
