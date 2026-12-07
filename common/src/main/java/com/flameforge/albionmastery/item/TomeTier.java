package com.flameforge.albionmastery.item;

import net.minecraft.world.item.Rarity;

import javax.annotation.Nullable;
import java.util.Locale;

/** 专精之书的档位，从低到高。顺序就是配置快照里经验数组的顺序，只能往后加。 */
public enum TomeTier {
    ADEPT("adept", Rarity.UNCOMMON, 2_000),
    EXPERT("expert", Rarity.UNCOMMON, 4_000),
    MASTER("master", Rarity.RARE, 10_000),
    GRANDMASTER("grandmaster", Rarity.EPIC, 20_000),
    ELDER("elder", Rarity.EPIC, 40_000);

    private final String id;
    private final Rarity rarity;
    private final int defaultXp;

    TomeTier(String id, Rarity rarity, int defaultXp) {
        this.id = id;
        this.rarity = rarity;
        this.defaultXp = defaultXp;
    }

    /** 配置和战利品列表里写的名字。 */
    public String id() {
        return this.id;
    }

    public String itemId() {
        return "mastery_tome_" + this.id;
    }

    public Rarity rarity() {
        return this.rarity;
    }

    public int defaultXp() {
        return this.defaultXp;
    }

    @Nullable
    public static TomeTier byId(String id) {
        String key = id.trim().toLowerCase(Locale.ROOT);
        for (TomeTier tier : values()) {
            if (tier.id.equals(key)) {
                return tier;
            }
        }
        return null;
    }
}
