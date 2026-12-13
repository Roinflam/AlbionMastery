package com.flameforge.albionmastery.mastery.spec;

import com.flameforge.albionmastery.weapon.WeaponKeys;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 枚举名和 id 存进玩家存档，不能改名，只能加新的；显示名在语言文件里。
// 每个特化属于一个系别（family），两个槽不能装同系的；同一来源内按系别排列，界面按这个顺序分组。
public enum Specialization {

    GUN_STANDARD(WeaponKeys.PROVIDER_TACZ_GUN, "standard", ""),

    GUN_EXTENDED_MAG(WeaponKeys.PROVIDER_TACZ_GUN, "extended_mag", "magazine"),
    GUN_COMPACT_MAG(WeaponKeys.PROVIDER_TACZ_GUN, "compact_mag", "magazine"),
    GUN_JUNGLE_CLIP(WeaponKeys.PROVIDER_TACZ_GUN, "jungle_clip", "magazine"),
    GUN_DRUM_MAGAZINE(WeaponKeys.PROVIDER_TACZ_GUN, "drum_magazine", "magazine"),
    GUN_BOTTOM_LOAD(WeaponKeys.PROVIDER_TACZ_GUN, "bottom_load", "magazine"),

    GUN_HEAVY_AMMO(WeaponKeys.PROVIDER_TACZ_GUN, "heavy_ammo", "ammo"),
    GUN_HOLLOW_POINT(WeaponKeys.PROVIDER_TACZ_GUN, "hollow_point", "ammo"),
    GUN_SIPHON_ROUNDS(WeaponKeys.PROVIDER_TACZ_GUN, "siphon_rounds", "ammo"),
    GUN_TRACER_ROUNDS(WeaponKeys.PROVIDER_TACZ_GUN, "tracer_rounds", "ammo"),
    GUN_ARMOR_PIERCING(WeaponKeys.PROVIDER_TACZ_GUN, "armor_piercing", "ammo"),
    GUN_SOFT_POINT(WeaponKeys.PROVIDER_TACZ_GUN, "soft_point", "ammo"),
    GUN_HOT_LOAD(WeaponKeys.PROVIDER_TACZ_GUN, "hot_load", "ammo"),
    GUN_PENETRATOR(WeaponKeys.PROVIDER_TACZ_GUN, "penetrator", "ammo"),
    GUN_INCENDIARY(WeaponKeys.PROVIDER_TACZ_GUN, "incendiary", "ammo"),

    GUN_MATCH_BARREL(WeaponKeys.PROVIDER_TACZ_GUN, "match_barrel", "muzzle"),
    GUN_SUPPRESSOR(WeaponKeys.PROVIDER_TACZ_GUN, "suppressor", "muzzle"),
    GUN_MUZZLE_BRAKE(WeaponKeys.PROVIDER_TACZ_GUN, "muzzle_brake", "muzzle"),

    GUN_RAPID_CYCLE(WeaponKeys.PROVIDER_TACZ_GUN, "rapid_cycle", "action"),
    GUN_HEAVY_BUFFER(WeaponKeys.PROVIDER_TACZ_GUN, "heavy_buffer", "action"),
    GUN_STRAIGHT_PULL(WeaponKeys.PROVIDER_TACZ_GUN, "straight_pull", "action"),

    GUN_TACTICAL_GRIP(WeaponKeys.PROVIDER_TACZ_GUN, "tactical_grip", "furniture"),
    GUN_MARKSMAN_STOCK(WeaponKeys.PROVIDER_TACZ_GUN, "marksman_stock", "furniture"),
    GUN_LIGHT_FRAME(WeaponKeys.PROVIDER_TACZ_GUN, "light_frame", "furniture"),

    GUN_POINT_SHOOTING(WeaponKeys.PROVIDER_TACZ_GUN, "point_shooting", "training"),
    GUN_VETERAN_MANUAL(WeaponKeys.PROVIDER_TACZ_GUN, "veteran_manual", "training"),
    GUN_AMMO_DISCIPLINE(WeaponKeys.PROVIDER_TACZ_GUN, "ammo_discipline", "training"),
    GUN_BREACHER(WeaponKeys.PROVIDER_TACZ_GUN, "breacher", "training"),
    GUN_LONGSHOT(WeaponKeys.PROVIDER_TACZ_GUN, "longshot", "training"),

    GUN_BANDOLIER(WeaponKeys.PROVIDER_TACZ_GUN, "bandolier", "kit"),
    GUN_FIELD_DRESSING(WeaponKeys.PROVIDER_TACZ_GUN, "field_dressing", "kit"),
    GUN_QUICKDRAW(WeaponKeys.PROVIDER_TACZ_GUN, "quickdraw", "kit"),
    GUN_ADRENALINE(WeaponKeys.PROVIDER_TACZ_GUN, "adrenaline", "kit"),

    MELEE_STANDARD(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "standard", ""),

    MELEE_WRAPPED_GRIP(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "wrapped_grip", "handle"),
    MELEE_SHORT_GRIP(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "short_grip", "handle"),
    MELEE_BALANCED_POMMEL(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "balanced_pommel", "handle"),

    MELEE_WEIGHTED_HEAD(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "weighted_head", "blade"),
    MELEE_HARDENED_TIP(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "hardened_tip", "blade"),
    MELEE_FORGED_STEEL(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "forged_steel", "blade"),

    MELEE_SERRATED_EDGE(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "serrated_edge", "edge"),
    MELEE_KEEN_EDGE(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "keen_edge", "edge"),
    MELEE_RECURVE_BLADE(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "recurve_blade", "edge"),
    MELEE_BLOOD_GROOVE(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "blood_groove", "edge"),
    MELEE_VENOM_EDGE(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "venom_edge", "edge"),

    MELEE_BLEEDER(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "bleeder", "tactic"),
    MELEE_TRENCH_KNIFE(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "trench_knife", "tactic"),
    MELEE_HUNTING_KNIFE(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "hunting_knife", "tactic"),
    MELEE_BLOODLUST(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "bloodlust", "tactic"),

    MELEE_WHETSTONE(WeaponKeys.PROVIDER_LRTACTICAL_MELEE, "whetstone", "care"),

    BLADE_STANDARD(WeaponKeys.PROVIDER_SLASHBLADE, "standard", ""),

    BLADE_POLISH(WeaponKeys.PROVIDER_SLASHBLADE, "polish", "fitting"),
    BLADE_MEITO(WeaponKeys.PROVIDER_SLASHBLADE, "meito", "fitting"),
    BLADE_ZANTETSU(WeaponKeys.PROVIDER_SLASHBLADE, "zantetsu", "fitting"),
    BLADE_RAIKIRI(WeaponKeys.PROVIDER_SLASHBLADE, "raikiri", "fitting"),

    BLADE_PHANTOM(WeaponKeys.PROVIDER_SLASHBLADE, "phantom", "phantom"),
    BLADE_ONIKOKU(WeaponKeys.PROVIDER_SLASHBLADE, "onikoku", "phantom"),

    BLADE_IAI(WeaponKeys.PROVIDER_SLASHBLADE, "iai", "art"),
    BLADE_MIKIRI(WeaponKeys.PROVIDER_SLASHBLADE, "mikiri", "art"),
    BLADE_COMBO(WeaponKeys.PROVIDER_SLASHBLADE, "combo", "art"),
    BLADE_MUSOU(WeaponKeys.PROVIDER_SLASHBLADE, "musou", "art"),

    BLADE_HAISUI(WeaponKeys.PROVIDER_SLASHBLADE, "haisui", "mind"),
    BLADE_SHINKEN(WeaponKeys.PROVIDER_SLASHBLADE, "shinken", "mind"),
    BLADE_SHUGYO(WeaponKeys.PROVIDER_SLASHBLADE, "shugyo", "mind"),
    BLADE_SHINSOKU(WeaponKeys.PROVIDER_SLASHBLADE, "shinsoku", "mind"),
    BLADE_SOUL_EATER(WeaponKeys.PROVIDER_SLASHBLADE, "soul_eater", "mind"),
    BLADE_SHURA(WeaponKeys.PROVIDER_SLASHBLADE, "shura", "mind"),

    SPELL_STANDARD(WeaponKeys.PROVIDER_IRONS_SPELLS, "standard", ""),

    SPELL_FOCUS_CRYSTAL(WeaponKeys.PROVIDER_IRONS_SPELLS, "focus_crystal", "focus"),
    SPELL_ECHO_CRYSTAL(WeaponKeys.PROVIDER_IRONS_SPELLS, "echo_crystal", "focus"),

    SPELL_THRIFTY_INK(WeaponKeys.PROVIDER_IRONS_SPELLS, "thrifty_ink", "ink"),
    SPELL_SEARING_INK(WeaponKeys.PROVIDER_IRONS_SPELLS, "searing_ink", "ink"),

    SPELL_COOLDOWN_RUNE(WeaponKeys.PROVIDER_IRONS_SPELLS, "cooldown_rune", "rune"),
    SPELL_SHORTHAND_RUNE(WeaponKeys.PROVIDER_IRONS_SPELLS, "shorthand_rune", "rune"),
    SPELL_DOUBLE_BINDING(WeaponKeys.PROVIDER_IRONS_SPELLS, "double_binding", "rune"),

    SPELL_HUNTER_CHAPTER(WeaponKeys.PROVIDER_IRONS_SPELLS, "hunter_chapter", "chapter"),
    SPELL_DUEL_CHAPTER(WeaponKeys.PROVIDER_IRONS_SPELLS, "duel_chapter", "chapter"),
    SPELL_STUDY_NOTES(WeaponKeys.PROVIDER_IRONS_SPELLS, "study_notes", "chapter"),
    SPELL_CHAIN_BOOKMARK(WeaponKeys.PROVIDER_IRONS_SPELLS, "chain_bookmark", "chapter"),
    SPELL_FAR_CHAPTER(WeaponKeys.PROVIDER_IRONS_SPELLS, "far_chapter", "chapter"),

    SPELL_SOUL_SIGIL(WeaponKeys.PROVIDER_IRONS_SPELLS, "soul_sigil", "seal"),
    SPELL_EXECUTION_SEAL(WeaponKeys.PROVIDER_IRONS_SPELLS, "execution_seal", "seal"),
    SPELL_SUNDER_SEAL(WeaponKeys.PROVIDER_IRONS_SPELLS, "sunder_seal", "seal"),
    SPELL_ARCANE_SEAL(WeaponKeys.PROVIDER_IRONS_SPELLS, "arcane_seal", "seal"),
    SPELL_SOUL_HARVEST(WeaponKeys.PROVIDER_IRONS_SPELLS, "soul_harvest", "seal"),

    GLYPH_STANDARD(WeaponKeys.PROVIDER_ARS_NOUVEAU, "standard", ""),

    GLYPH_SOURCE_GEM(WeaponKeys.PROVIDER_ARS_NOUVEAU, "source_gem", "catalyst"),
    GLYPH_SEARING_INK(WeaponKeys.PROVIDER_ARS_NOUVEAU, "searing_ink", "catalyst"),

    GLYPH_THRIFTY_QUILL(WeaponKeys.PROVIDER_ARS_NOUVEAU, "thrifty_quill", "quill"),
    GLYPH_STUDY_NOTES(WeaponKeys.PROVIDER_ARS_NOUVEAU, "study_notes", "quill"),

    GLYPH_SOUL_RIBBON(WeaponKeys.PROVIDER_ARS_NOUVEAU, "soul_ribbon", "ribbon"),
    GLYPH_CHAIN_RUNE(WeaponKeys.PROVIDER_ARS_NOUVEAU, "chain_rune", "ribbon"),

    GLYPH_HUNTER_PAGE(WeaponKeys.PROVIDER_ARS_NOUVEAU, "hunter_page", "page"),
    GLYPH_DUEL_PAGE(WeaponKeys.PROVIDER_ARS_NOUVEAU, "duel_page", "page"),
    GLYPH_FAR_PAGE(WeaponKeys.PROVIDER_ARS_NOUVEAU, "far_page", "page"),

    GLYPH_EXECUTE_RUNE(WeaponKeys.PROVIDER_ARS_NOUVEAU, "execute_rune", "inscription"),
    GLYPH_SUNDER_RUNE(WeaponKeys.PROVIDER_ARS_NOUVEAU, "sunder_rune", "inscription"),
    GLYPH_SOURCE_SURGE(WeaponKeys.PROVIDER_ARS_NOUVEAU, "source_surge", "inscription"),

    GLYPH_SWIFT_FORM(WeaponKeys.PROVIDER_ARS_NOUVEAU, "swift_form", "form"),
    GLYPH_PIERCING_FORM(WeaponKeys.PROVIDER_ARS_NOUVEAU, "piercing_form", "form"),

    SWORD_STANDARD(WeaponKeys.PROVIDER_VANILLA_MELEE, "standard", ""),

    SWORD_TEMPERED_EDGE(WeaponKeys.PROVIDER_VANILLA_MELEE, "tempered_edge", "blade"),
    SWORD_LIGHT_BLADE(WeaponKeys.PROVIDER_VANILLA_MELEE, "light_blade", "blade"),
    SWORD_FINE_STEEL(WeaponKeys.PROVIDER_VANILLA_MELEE, "fine_steel", "blade"),

    SWORD_SERRATED(WeaponKeys.PROVIDER_VANILLA_MELEE, "serrated", "edge"),
    SWORD_ARMOR_PIERCER(WeaponKeys.PROVIDER_VANILLA_MELEE, "armor_piercer", "edge"),
    SWORD_KEEN_EDGE(WeaponKeys.PROVIDER_VANILLA_MELEE, "keen_edge", "edge"),
    SWORD_FULLER(WeaponKeys.PROVIDER_VANILLA_MELEE, "fuller", "edge"),
    SWORD_RAPIER_POINT(WeaponKeys.PROVIDER_VANILLA_MELEE, "rapier_point", "edge"),
    SWORD_FLAME_EDGE(WeaponKeys.PROVIDER_VANILLA_MELEE, "flame_edge", "edge"),

    SWORD_BALANCED_POMMEL(WeaponKeys.PROVIDER_VANILLA_MELEE, "balanced_pommel", "hilt"),
    SWORD_QUICK_SCABBARD(WeaponKeys.PROVIDER_VANILLA_MELEE, "quick_scabbard", "hilt"),

    SWORD_DUELIST(WeaponKeys.PROVIDER_VANILLA_MELEE, "duelist", "art"),
    SWORD_HUNTING_SWORD(WeaponKeys.PROVIDER_VANILLA_MELEE, "hunting_sword", "art"),
    SWORD_BLEEDER(WeaponKeys.PROVIDER_VANILLA_MELEE, "bleeder", "art"),
    SWORD_WHETSTONE(WeaponKeys.PROVIDER_VANILLA_MELEE, "whetstone", "art"),
    SWORD_TRIUMPH(WeaponKeys.PROVIDER_VANILLA_MELEE, "triumph", "art"),

    BOW_STANDARD(WeaponKeys.PROVIDER_BOW, "standard", ""),

    BOW_HEAVY_LIMBS(WeaponKeys.PROVIDER_BOW, "heavy_limbs", "limb"),
    BOW_RECURVE_LIMBS(WeaponKeys.PROVIDER_BOW, "recurve_limbs", "limb"),

    BOW_FINE_STRING(WeaponKeys.PROVIDER_BOW, "fine_string", "string"),
    BOW_BOWSTRING_WAX(WeaponKeys.PROVIDER_BOW, "bowstring_wax", "string"),
    BOW_EAGLE_EYE(WeaponKeys.PROVIDER_BOW, "eagle_eye", "string"),

    BOW_BARBED_HEADS(WeaponKeys.PROVIDER_BOW, "barbed_heads", "head"),
    BOW_BODKIN_HEADS(WeaponKeys.PROVIDER_BOW, "bodkin_heads", "head"),
    BOW_BROADHEAD_HEADS(WeaponKeys.PROVIDER_BOW, "broadhead_heads", "head"),
    BOW_FIRE_ARROWS(WeaponKeys.PROVIDER_BOW, "fire_arrows", "head"),

    BOW_LIGHT_SHAFTS(WeaponKeys.PROVIDER_BOW, "light_shafts", "shaft"),
    BOW_RAPID_SHAFTS(WeaponKeys.PROVIDER_BOW, "rapid_shafts", "shaft"),
    BOW_PIERCE_SHAFTS(WeaponKeys.PROVIDER_BOW, "pierce_shafts", "shaft"),
    BOW_FROST_SHAFTS(WeaponKeys.PROVIDER_BOW, "frost_shafts", "shaft"),

    BOW_HUNTER_QUIVER(WeaponKeys.PROVIDER_BOW, "hunter_quiver", "quiver"),
    BOW_WAR_QUIVER(WeaponKeys.PROVIDER_BOW, "war_quiver", "quiver"),
    BOW_RECOVERY_QUIVER(WeaponKeys.PROVIDER_BOW, "recovery_quiver", "quiver"),

    TINKER_STANDARD(WeaponKeys.PROVIDER_TCONSTRUCT, "standard", ""),

    TINKER_HEAVY_HEAD(WeaponKeys.PROVIDER_TCONSTRUCT, "heavy_head", "head"),
    TINKER_KEEN_HEAD(WeaponKeys.PROVIDER_TCONSTRUCT, "keen_head", "head"),
    TINKER_BROAD_HEAD(WeaponKeys.PROVIDER_TCONSTRUCT, "broad_head", "head"),

    TINKER_LIGHT_HANDLE(WeaponKeys.PROVIDER_TCONSTRUCT, "light_handle", "handle"),
    TINKER_LONG_HANDLE(WeaponKeys.PROVIDER_TCONSTRUCT, "long_handle", "handle"),
    TINKER_GRIPPED_HANDLE(WeaponKeys.PROVIDER_TCONSTRUCT, "gripped_handle", "handle"),

    TINKER_SOUL_BINDING(WeaponKeys.PROVIDER_TCONSTRUCT, "soul_binding", "binding"),
    TINKER_STURDY_BINDING(WeaponKeys.PROVIDER_TCONSTRUCT, "sturdy_binding", "binding"),
    TINKER_EMBER_BINDING(WeaponKeys.PROVIDER_TCONSTRUCT, "ember_binding", "binding"),

    TINKER_ARMOR_BREAK(WeaponKeys.PROVIDER_TCONSTRUCT, "armor_break", "forging"),
    TINKER_EXECUTION(WeaponKeys.PROVIDER_TCONSTRUCT, "execution", "forging"),
    TINKER_HUNT(WeaponKeys.PROVIDER_TCONSTRUCT, "hunt", "forging"),
    TINKER_FRENZY(WeaponKeys.PROVIDER_TCONSTRUCT, "frenzy", "forging"),

    SM_STANDARD(WeaponKeys.PROVIDER_SWEETMAGIC, "standard", ""),

    SM_DENSE_CORE(WeaponKeys.PROVIDER_SWEETMAGIC, "dense_core", "core"),
    SM_EFFICIENT_CORE(WeaponKeys.PROVIDER_SWEETMAGIC, "efficient_core", "core"),
    SM_RESONANT_CORE(WeaponKeys.PROVIDER_SWEETMAGIC, "resonant_core", "core"),

    SM_RAPID_FORMULA(WeaponKeys.PROVIDER_SWEETMAGIC, "rapid_formula", "formula"),
    SM_HEAVY_FORMULA(WeaponKeys.PROVIDER_SWEETMAGIC, "heavy_formula", "formula"),
    SM_STEADY_FORMULA(WeaponKeys.PROVIDER_SWEETMAGIC, "steady_formula", "formula"),

    SM_SIPHON_MEDIUM(WeaponKeys.PROVIDER_SWEETMAGIC, "siphon_medium", "medium"),
    SM_EMBER_MEDIUM(WeaponKeys.PROVIDER_SWEETMAGIC, "ember_medium", "medium"),
    SM_FROST_MEDIUM(WeaponKeys.PROVIDER_SWEETMAGIC, "frost_medium", "medium"),
    SM_CURSE_MEDIUM(WeaponKeys.PROVIDER_SWEETMAGIC, "curse_medium", "medium"),

    SM_HUNT(WeaponKeys.PROVIDER_SWEETMAGIC, "hunt", "study"),
    SM_DUEL(WeaponKeys.PROVIDER_SWEETMAGIC, "duel", "study"),
    SM_PIERCE(WeaponKeys.PROVIDER_SWEETMAGIC, "pierce", "study"),
    SM_SCHOLAR(WeaponKeys.PROVIDER_SWEETMAGIC, "scholar", "study"),

    IA_STANDARD(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "standard", ""),

    IA_HEAVY_CHARGE(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "heavy_charge", "powder"),
    IA_VOLATILE_POWDER(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "volatile_powder", "powder"),
    IA_QUICK_POWDER(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "quick_powder", "powder"),

    IA_SKIPPING_BALL(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "skipping_ball", "shot"),
    IA_HOMING_BALL(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "homing_ball", "shot"),
    IA_HARDENED_BALL(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "hardened_ball", "shot"),

    IA_FANNING_HAMMER(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "fanning_hammer", "lock"),
    IA_WHEELLOCK(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "wheellock", "lock"),
    IA_PADDED_STOCK(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "padded_stock", "lock"),

    IA_PAPER_CARTRIDGE(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "paper_cartridge", "loading"),
    IA_TAMPED_CHARGE(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "tamped_charge", "loading"),
    IA_THRIFTY_LOADING(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "thrifty_loading", "loading"),

    IA_QUICKSHOT(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "quickshot", "gunplay"),
    IA_LINE_VOLLEY(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "line_volley", "gunplay"),
    IA_BOUNTY_HUNTER(WeaponKeys.PROVIDER_IRONS_ARTIFICE, "bounty_hunter", "gunplay"),

    SE_STANDARD(WeaponKeys.PROVIDER_SPELL_ENGINE, "standard", ""),

    SE_ARCANE_FOCUS(WeaponKeys.PROVIDER_SPELL_ENGINE, "arcane_focus", "implement"),
    SE_LIGHT_STAFF(WeaponKeys.PROVIDER_SPELL_ENGINE, "light_staff", "implement"),

    SE_CHRONO_RUNE(WeaponKeys.PROVIDER_SPELL_ENGINE, "chrono_rune", "rune"),
    SE_SWIFT_RUNE(WeaponKeys.PROVIDER_SPELL_ENGINE, "swift_rune", "rune"),
    SE_CHAIN_RUNE(WeaponKeys.PROVIDER_SPELL_ENGINE, "chain_rune", "rune"),

    SE_HUNTER_TOME(WeaponKeys.PROVIDER_SPELL_ENGINE, "hunter_tome", "tome"),
    SE_DUEL_TOME(WeaponKeys.PROVIDER_SPELL_ENGINE, "duel_tome", "tome"),
    SE_SCHOLAR_NOTES(WeaponKeys.PROVIDER_SPELL_ENGINE, "scholar_notes", "tome"),
    SE_FAR_TOME(WeaponKeys.PROVIDER_SPELL_ENGINE, "far_tome", "tome"),

    SE_EXECUTION_MARK(WeaponKeys.PROVIDER_SPELL_ENGINE, "execution_mark", "mark"),
    SE_SUNDER_MARK(WeaponKeys.PROVIDER_SPELL_ENGINE, "sunder_mark", "mark"),
    SE_SOUL_MARK(WeaponKeys.PROVIDER_SPELL_ENGINE, "soul_mark", "mark"),
    SE_HARVEST_MARK(WeaponKeys.PROVIDER_SPELL_ENGINE, "harvest_mark", "mark"),
    SE_BLOOD_MARK(WeaponKeys.PROVIDER_SPELL_ENGINE, "blood_mark", "mark"),

    SS_STANDARD(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "standard", ""),

    SS_HEAVY_FORGING(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "heavy_forging", "forging"),
    SS_LIGHT_FORGING(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "light_forging", "forging"),

    SS_EXECUTIONER_EDGE(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "executioner_edge", "edge"),
    SS_SUNDERING_EDGE(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "sundering_edge", "edge"),
    SS_FLOWING_EDGE(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "flowing_edge", "edge"),
    SS_BLOODLETTER(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "bloodletter", "edge"),

    SS_RESONANT_GEM(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "resonant_gem", "gem"),
    SS_QUICKENING_GEM(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "quickening_gem", "gem"),
    SS_KEEN_GEM(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "keen_gem", "gem"),

    SS_WEIGHTED_POMMEL(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "weighted_pommel", "grip"),
    SS_LONG_HAFT(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "long_haft", "grip"),

    SS_DUELIST(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "duelist", "style"),
    SS_HUNTER(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "hunter", "style"),
    SS_SWORD_MANUAL(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "sword_manual", "style"),
    SS_TRIUMPH(WeaponKeys.PROVIDER_SIMPLY_SWORDS, "triumph", "style"),

    SW_STANDARD(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "standard", ""),

    SW_EXTENDED_MAG(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "extended_mag", "magazine"),
    SW_COMPACT_MAG(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "compact_mag", "magazine"),
    SW_DRUM_MAGAZINE(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "drum_magazine", "magazine"),
    SW_BOTTOM_LOAD(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "bottom_load", "magazine"),

    SW_HEAVY_AMMO(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "heavy_ammo", "ammo"),
    SW_HOLLOW_POINT(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "hollow_point", "ammo"),
    SW_ARMOR_PIERCING(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "armor_piercing", "ammo"),
    SW_SOFT_POINT(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "soft_point", "ammo"),
    SW_SIPHON_ROUNDS(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "siphon_rounds", "ammo"),
    SW_INCENDIARY(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "incendiary", "ammo"),

    SW_MATCH_BARREL(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "match_barrel", "muzzle"),
    SW_SUPPRESSOR(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "suppressor", "muzzle"),
    SW_MUZZLE_BRAKE(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "muzzle_brake", "muzzle"),

    SW_RAPID_CYCLE(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "rapid_cycle", "action"),
    SW_HEAVY_BUFFER(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "heavy_buffer", "action"),
    SW_STRAIGHT_PULL(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "straight_pull", "action"),

    SW_TACTICAL_GRIP(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "tactical_grip", "furniture"),
    SW_MARKSMAN_STOCK(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "marksman_stock", "furniture"),

    SW_POINT_SHOOTING(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "point_shooting", "training"),
    SW_VETERAN_MANUAL(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "veteran_manual", "training"),
    SW_BREACHER(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "breacher", "training"),
    SW_LONGSHOT(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "longshot", "training"),

    SW_BANDOLIER(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "bandolier", "kit"),
    SW_BALLISTIC_PLATE(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "ballistic_plate", "kit"),
    SW_ADRENALINE(WeaponKeys.PROVIDER_SUPERBWARFARE_GUN, "adrenaline", "kit"),

    PB_STANDARD(WeaponKeys.PROVIDER_POINTBLANK_GUN, "standard", ""),

    PB_EXTENDED_MAG(WeaponKeys.PROVIDER_POINTBLANK_GUN, "extended_mag", "magazine"),
    PB_COMPACT_MAG(WeaponKeys.PROVIDER_POINTBLANK_GUN, "compact_mag", "magazine"),
    PB_DRUM_MAGAZINE(WeaponKeys.PROVIDER_POINTBLANK_GUN, "drum_magazine", "magazine"),

    PB_HEAVY_AMMO(WeaponKeys.PROVIDER_POINTBLANK_GUN, "heavy_ammo", "ammo"),
    PB_HOLLOW_POINT(WeaponKeys.PROVIDER_POINTBLANK_GUN, "hollow_point", "ammo"),
    PB_ARMOR_PIERCING(WeaponKeys.PROVIDER_POINTBLANK_GUN, "armor_piercing", "ammo"),
    PB_SOFT_POINT(WeaponKeys.PROVIDER_POINTBLANK_GUN, "soft_point", "ammo"),
    PB_SIPHON_ROUNDS(WeaponKeys.PROVIDER_POINTBLANK_GUN, "siphon_rounds", "ammo"),
    PB_INCENDIARY(WeaponKeys.PROVIDER_POINTBLANK_GUN, "incendiary", "ammo"),

    PB_MATCH_BARREL(WeaponKeys.PROVIDER_POINTBLANK_GUN, "match_barrel", "muzzle"),
    PB_EXTENDED_BARREL(WeaponKeys.PROVIDER_POINTBLANK_GUN, "extended_barrel", "muzzle"),

    PB_RAPID_CYCLE(WeaponKeys.PROVIDER_POINTBLANK_GUN, "rapid_cycle", "action"),
    PB_HEAVY_BUFFER(WeaponKeys.PROVIDER_POINTBLANK_GUN, "heavy_buffer", "action"),

    PB_TACTICAL_GRIP(WeaponKeys.PROVIDER_POINTBLANK_GUN, "tactical_grip", "furniture"),
    PB_MARKSMAN_STOCK(WeaponKeys.PROVIDER_POINTBLANK_GUN, "marksman_stock", "furniture"),

    PB_POINT_SHOOTING(WeaponKeys.PROVIDER_POINTBLANK_GUN, "point_shooting", "training"),
    PB_VETERAN_MANUAL(WeaponKeys.PROVIDER_POINTBLANK_GUN, "veteran_manual", "training"),
    PB_BREACHER(WeaponKeys.PROVIDER_POINTBLANK_GUN, "breacher", "training"),
    PB_LONGSHOT(WeaponKeys.PROVIDER_POINTBLANK_GUN, "longshot", "training"),

    PB_QUICKDRAW(WeaponKeys.PROVIDER_POINTBLANK_GUN, "quickdraw", "kit"),
    PB_BALLISTIC_PLATE(WeaponKeys.PROVIDER_POINTBLANK_GUN, "ballistic_plate", "kit"),
    PB_ADRENALINE(WeaponKeys.PROVIDER_POINTBLANK_GUN, "adrenaline", "kit"),

    ARMOR_STANDARD(WeaponKeys.PROVIDER_ARMOR, "standard", ""),

    ARMOR_BATTLE_SCARS(WeaponKeys.PROVIDER_ARMOR, "battle_scars", "guard"),
    ARMOR_BULWARK(WeaponKeys.PROVIDER_ARMOR, "bulwark", "guard"),
    ARMOR_LIGHT_STEP(WeaponKeys.PROVIDER_ARMOR, "light_step", "guard"),

    ARMOR_UNDYING(WeaponKeys.PROVIDER_ARMOR, "undying", "survival"),
    ARMOR_EMBER_SHIELD(WeaponKeys.PROVIDER_ARMOR, "ember_shield", "survival"),
    ARMOR_BLOODLUST(WeaponKeys.PROVIDER_ARMOR, "bloodlust", "survival"),

    ARMOR_THORN_ECHO(WeaponKeys.PROVIDER_ARMOR, "thorn_echo", "counter"),
    ARMOR_SHOCKWAVE(WeaponKeys.PROVIDER_ARMOR, "shockwave", "counter"),
    ARMOR_VENGEANCE(WeaponKeys.PROVIDER_ARMOR, "vengeance", "counter"),

    ARMOR_RESONANCE(WeaponKeys.PROVIDER_ARMOR, "resonance", "craft"),
    ARMOR_CRAFTSMANSHIP(WeaponKeys.PROVIDER_ARMOR, "craftsmanship", "craft"),
    ARMOR_ELEMENTAL_WARD(WeaponKeys.PROVIDER_ARMOR, "elemental_ward", "craft");

    private final String sourceId;

    private final String id;

    private final String key;

    // 两个槽里的特化不能同系：扩容弹匣配弹鼓、两种弹药叠在一起装不上，数值上也会叠到失控。
    // 制式是空串，不参与这条规则。
    private final String family;

    Specialization(String sourceId, String id, String family) {
        this.sourceId = sourceId;
        this.id = id;
        this.key = sourceId + "|" + id;
        this.family = family;
    }

    public String sourceId() {
        return this.sourceId;
    }

    public String id() {
        return this.id;
    }

    public String key() {
        return this.key;
    }

    public String family() {
        return this.family;
    }

    public String familyKey() {
        return "spec_family.albionmastery." + this.sourceId + "." + this.family;
    }

    public boolean conflictsWith(@Nullable Specialization other) {
        return other != null && other != this && !this.isStandard() && !other.isStandard()
                && this.sourceId.equals(other.sourceId) && this.family.equals(other.family);
    }

    public boolean isStandard() {
        return "standard".equals(this.id);
    }

    public String nameKey() {
        return "spec.albionmastery." + this.sourceId + "." + this.id;
    }

    // 只有制式用这个键；其余特化的说明由客户端 SpecDescriber 按服务端下发的数值生成，服主改了配置界面上的数字跟着变。
    public String gainKey() {
        return "spec.albionmastery." + this.sourceId + "." + this.id + ".gain";
    }

    public String configSection() {
        return this.sourceId + "_" + this.id;
    }

    // byKey 在开火、命中、每 tick 的射速 / 开镜修正里都会走到；values() 每次都复制数组再逐个比字符串，放热路径上不划算，所以类加载时建一次表。
    private static final Map<String, Specialization> BY_KEY;
    private static final Map<String, List<Specialization>> BY_SOURCE;
    private static final Map<String, Specialization> STANDARD_BY_SOURCE;

    static {
        Map<String, Specialization> byKey = new HashMap<>();
        Map<String, List<Specialization>> bySource = new HashMap<>();
        Map<String, Specialization> standards = new HashMap<>();
        for (Specialization spec : values()) {
            byKey.put(spec.key, spec);
            bySource.computeIfAbsent(spec.sourceId, id -> new ArrayList<>()).add(spec);
            if (spec.isStandard()) {
                standards.put(spec.sourceId, spec);
            }
        }
        Map<String, List<Specialization>> frozen = new HashMap<>();
        bySource.forEach((id, list) -> frozen.put(id, List.copyOf(list)));
        BY_KEY = Map.copyOf(byKey);
        BY_SOURCE = Map.copyOf(frozen);
        STANDARD_BY_SOURCE = Map.copyOf(standards);
    }

    public static List<Specialization> forSource(String sourceId) {
        // 传 null 要返回空表；不可变 Map 查 null 会抛异常
        return sourceId == null ? List.of() : BY_SOURCE.getOrDefault(sourceId, List.of());
    }

    @Nullable
    public static Specialization standardOf(String sourceId) {
        return sourceId == null ? null : STANDARD_BY_SOURCE.get(sourceId);
    }

    @Nullable
    public static Specialization byKey(@Nullable String key) {
        return key == null || key.isEmpty() ? null : BY_KEY.get(key);
    }
}
