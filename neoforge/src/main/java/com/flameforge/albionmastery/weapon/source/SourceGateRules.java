package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.weapon.source.rules.ArsNouveauRules;
import com.flameforge.albionmastery.weapon.source.rules.BetterCombatRules;
import com.flameforge.albionmastery.weapon.source.rules.CustomNpcsRules;
import com.flameforge.albionmastery.weapon.source.rules.FtbQuestsRules;
import com.flameforge.albionmastery.weapon.source.rules.IronsArtificeRules;
import com.flameforge.albionmastery.weapon.source.rules.IronsRules;
import com.flameforge.albionmastery.weapon.source.rules.LrTacticalRules;
import com.flameforge.albionmastery.weapon.source.rules.PointBlankRules;
import com.flameforge.albionmastery.weapon.source.rules.SimplySwordsRules;
import com.flameforge.albionmastery.weapon.source.rules.SlashBladeRules;
import com.flameforge.albionmastery.weapon.source.rules.SpellEngineRules;
import com.flameforge.albionmastery.weapon.source.rules.SuperbWarfareRules;
import com.flameforge.albionmastery.weapon.source.rules.SweetMagicRules;
import com.flameforge.albionmastery.weapon.source.rules.TaczRules;
import com.flameforge.albionmastery.weapon.source.rules.TinkersRules;

import java.util.List;

/**
 * 闸门规则表。每个来源的规则在 {@code rules} 包里各自一个文件，改哪个来源只动那一份。
 */
public final class SourceGateRules {

    public static final String TACZ = "tacz";
    public static final String LRTACTICAL = "lrtactical";
    public static final String SLASHBLADE = "slashblade";
    public static final String IRONS = "irons_spellbooks";
    public static final String IRONS_ARTIFICE = "irons_artifice";
    public static final String ARS_NOUVEAU = "ars_nouveau";
    public static final String SWEETMAGIC = "sweetmagic";
    public static final String TINKERS = "tconstruct";
    public static final String FTBQUESTS = "ftbquests";
    public static final String CUSTOMNPCS = "customnpcs";
    public static final String SPELL_ENGINE = "spell_engine";
    public static final String SIMPLY_SWORDS = "simplyswords";
    public static final String BETTER_COMBAT = "bettercombat";
    public static final String SUPERB_WARFARE = "superbwarfare";
    public static final String POINT_BLANK = "pointblank";

    /** 不是来源、只作 Mixin 前置判断的模组。 */
    public static final String PLAYER_ANIMATOR = "playeranimator";

    private SourceGateRules() {
    }

    static List<SourceRule> all() {
        return List.of(
                TaczRules.rule(),
                LrTacticalRules.rule(),
                SlashBladeRules.rule(),
                IronsRules.rule(),
                IronsArtificeRules.rule(),
                ArsNouveauRules.rule(),
                SweetMagicRules.rule(),
                TinkersRules.rule(),
                FtbQuestsRules.rule(),
                CustomNpcsRules.rule(),
                SpellEngineRules.rule(),
                SimplySwordsRules.rule(),
                BetterCombatRules.rule(),
                PointBlankRules.rule(),
                SuperbWarfareRules.rule());
    }
}
