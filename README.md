<div align="center">

<img src="https://cdn.modrinth.com/data/cached_images/6d4fe62679315f9998eea2225731a16ae3a1ec5b_0.webp" alt="Albion Mastery" width="800">

# Albion Mastery | 阿尔比恩专精

[![CurseForge Downloads](https://cf.way2muchnoise.eu/full_albion-mastery_downloads.svg?badge_style=for_the_badge)](https://www.curseforge.com/minecraft/mc-mods/albion-mastery)
[![Modrinth Downloads](https://img.shields.io/modrinth/dt/albionmastery?style=for-the-badge&logo=modrinth&label=Modrinth)](https://modrinth.com/mod/albionmastery)
[![MC Version](https://img.shields.io/badge/Minecraft-1.20.1-brightgreen?style=for-the-badge&logo=minecraft)](https://minecraft.net)
[![Forge](https://img.shields.io/badge/Forge-47.x-orange?style=for-the-badge)](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html)
[![Fabric](https://img.shields.io/badge/Fabric-0.16.14%2B-dbd0b4?style=for-the-badge)](https://fabricmc.net)
[![License](https://img.shields.io/badge/License-CC%20BY--NC--SA%204.0-lightgrey?style=for-the-badge)](LICENSE)

[![GitHub](https://img.shields.io/badge/GitHub-Roinflam-181717?style=for-the-badge&logo=github)](https://github.com/Roinflam)
[![Bilibili](https://img.shields.io/badge/Bilibili-@Roinflam-00A1D6?style=for-the-badge&logo=bilibili)](https://space.bilibili.com/285030707/)

</div>

<details open>
<summary><h2>English</h2></summary>

**Albion Mastery** is a weapon mastery system for Minecraft 1.20.1 (Forge and Fabric). It finds the weapons in the mods you already have installed (guns, melee weapons, blades, spells, bows) and lets every weapon level up as you fight with it. Mastery is tracked on three rings, from the weapon source to the weapon type to the single weapon, and each ring gives a damage bonus. Once a weapon type is trained far enough you can pick specializations that trade one strength for another.

### Features

- **Three mastery rings**: source (for example TACZ guns) → type (rifles) → single weapon. Kills give XP to all three; the inner rings need more XP per level.
- **Specializations**: every weapon type has up to four slots (normal, breakthrough, normal, breakthrough). Each source has its own options with real gains and costs: fire rate, ADS time, recoil and spread for guns; reach and backstab for swords; SA damage and proud souls for SlashBlade; mana cost, cooldown and double casting for spells, and more. Gains and costs grow together as you level a specialization.
  - **Long-term progression**: normal specializations level 1–5 with mod points earned from source level (plus a few from Mastery Rank); a maxed one can be pushed through to ★1–★5 with breakthrough points earned from type level and maxed weapons.
  - **Weapon gate**: the first slot opens once a single weapon reaches its level cap; higher ranks lower that requirement, and a fully trained type skips it. Slots 2–4 open with type and source level.
  - **Respec**: refund all mod points of a source or all breakthrough points of a type at any time (the first time is free, then a 24-hour cooldown).
  - **Three page layouts**: left slot column, top slot bar (default) or list + detail. Switch with the button in the top bar; hover a card for the per-level table.
  - Slot count, unlock thresholds, per-level scaling and costs, point income, rank reduction, per-weapon XP and damage multipliers are all configurable.
- **Mastery Rank**: an account-wide rank that grows with the total level of all your weapons, with a promotion animation and a road view of every rank.
- **Leaderboards**: overall, daily, weekly and monthly. Click a player to see their whole mastery map and specializations.
- **Armor mastery**: every armor piece you wear gains XP from kills, grouped by slot (helmet, chestplate, leggings, boots). Mastery increases the attributes that come with the armor, such as armor, toughness and bonus max health, but not speed attributes, and the tooltip shows the bonus on the vanilla attribute line. Armor has its own specializations, called tempering: 12 options in four groups, and all worn pieces apply together.
- **Tomes of Mastery**: consumable books in five tiers (Adept's, Expert's, Master's, Grandmaster's and Elder's). Using one with a weapon in the other hand gives mastery XP to that weapon and to the armor being worn; with no weapon in the other hand, the XP goes to the worn armor only. Tomes are found in chest loot: the two lower tiers in common chests, the three higher tiers only in the treasure chests of certain structures. Tomes are added only to loot tables that come with the game or with a mod. A loot table replaced by a data pack receives none, which in 1.21.1 includes the chests changed by the Villager Trade Rebalance experiment. NeoForge 1.21.1 is the exception, where replaced loot tables receive tomes as well. The XP of each tier (2,000 / 4,000 / 10,000 / 20,000 / 40,000 by default) and the loot tables are configurable.
- **Staged level cap** (off by default, intended for modpack authors): mastery levels stop at a cap that rises in stages, 20 / 40 / 60 / 80 by default, then the normal maximum. `/albionmastery cap unlock <player>` opens the next stage for a player, so progression can be tied to quests or bosses. XP from kills, tomes and commands all stop at the current cap.
- **Automatic weapon detection**: installed gun packs and blade packs are read automatically; sources that aren't installed simply don't appear. Server owners can add or exclude items in the config, either one by one, by item tag, or by name with the `*` wildcard.
- **Server authoritative**: all bonuses are applied on the server; the client only displays synced data.
- **In-game config screen**: Mods → Albion Mastery → Config (on Fabric, through Mod Menu). Every option of the config files is listed there with its range and description.

### Supported platforms and sources

Version 1.4.3 is released as four builds: Forge 1.20.1, Fabric 1.20.1, NeoForge 1.21.1 and Fabric 1.21.1 (the 1.21.1 builds come from the `1.21.1` branch). All sources are optional and can be combined freely. The table lists the minimum supported version of each mod; "–" means the mod has no build for that platform.

| Source | Forge 1.20.1 | Fabric 1.20.1 | NeoForge 1.21.1 | Fabric 1.21.1 |
| --- | --- | --- | --- | --- |
| Vanilla and modded melee weapons, bows, crossbows | Yes | Yes | Yes | Yes |
| Vanilla and modded armor (helmets, chestplates, leggings, boots) | Yes | Yes | Yes | Yes |
| TACZ (guns) | 1.1.4 | TaCZ: Refabricated, based on TACZ 1.2.0 | 1.1.6 | TaCZ: Refabricated, based on TACZ 1.2.0 |
| LR Tactical (TACZ melee addon) | 0.2.4 | – | 0.4.3 | – |
| SlashBlade Resharped and its addons | 1.4.44 | SlashBlade: Refabricated, based on Resharped 1.9.65 | 2.0.2 | SlashBlade: Refabricated, based on Resharped 2.0.5 |
| Iron's Spells 'n Spellbooks | 3.4.0.1 | – | 3.8.0 | – |
| Iron's Arms 'n Artifice (guns) | 1.1.0 | – | 1.1.1 | – |
| Ars Nouveau (spell glyphs) | 4.12 | – | 5.13 | – |
| Tinkers' Construct | Any version | Hephaestus 3.6.4 | – | – |
| Sweet Magic | Any version | – | – | – |
| Spell Engine (spells and weapon skills) | 1.10 | 1.10 | 1.10 | 1.10 |
| Simply Swords | Any version | Any version | Any version | Any version |
| Point Blank (guns) | 1.9.6 | 1.11.1 | 2.2.0 | 2.2.0 |
| Superb Warfare (guns) | 0.8.9 | Superb Warfare ReFabricated 0.8.9 | 0.8.9 | Superb Warfare ReFabricated 0.8.9 |
| Better Combat (compatibility, not a source) | 1.7.3 | 1.7.3 | 2.1.0 | 2.1.0 |
| FTB Quests ("Mastery Rank" task type) | 2001.4 | 2001.4 | 2101.1.38 | 2101.1.38 |

- If an installed mod is older than the minimum version, the game still loads. That source stays disabled, the server log shows one warning, and operators get one chat message when they join.
- Superb Warfare: damage and XP work from 0.8.9. The handling specializations (fire rate, reload, bolt cycling, magazine, spread) require 0.8.9.2.
- Better Combat does not add weapons. With it installed, every target hit by one sweep counts, and off-hand attacks are credited to the off-hand weapon.
- Mastery data is read by all four builds, so a world can move between Forge, NeoForge and Fabric without losing progress, provided both sides run 1.2.0 or newer. Back up `playerdata` before going back to 1.1.x: older versions cannot read data saved by a Fabric build and discard the specializations of the sources added in 1.2.0.

### Usage

- Press **B** to open the mastery screen (rebindable in Controls). Drag to pan, scroll to zoom, click a node for details.
- Operators can use `/albionmastery help` for the management and debug commands.

### Requirements

| Build | Loader | Also required |
| --- | --- | --- |
| Minecraft 1.20.1, Forge | Forge 47.x | – |
| Minecraft 1.20.1, Fabric | Fabric Loader 0.16.14 or newer | Fabric API 0.92.6 or newer |
| Minecraft 1.21.1, NeoForge | NeoForge 21.1.265 or newer | – |
| Minecraft 1.21.1, Fabric | Fabric Loader 0.16.14 or newer | Fabric API 0.116.0 or newer |

Install the same build on both the server and the client. Cloth Config is bundled in every build. The Fabric builds also bundle Forge Config API Port, and the 1.20.1 Fabric build bundles Reach Entity Attributes. On Fabric the config screen opens from Mod Menu, which is optional.

Some source mods require a newer Fabric Loader than Albion Mastery. For the versions tested:

- 1.20.1: TaCZ: Refabricated 1.0.1, Hephaestus 3.6.4.305 and Superb Warfare ReFabricated 0.8.9.2 require 0.17.2.
- 1.21.1: TaCZ: Refabricated 1.0.1, SlashBlade: Refabricated 1.5.1 and Superb Warfare ReFabricated 0.8.9.2 require 0.17.2. Point Blank 2.2.0 requires 0.18.4. Fabric Language Kotlin 1.14.2, required by Superb Warfare ReFabricated, requires 0.19.5.

### Building from source

The project has three Gradle modules:

- `common`: code that does not depend on a mod loader. It is compiled into both jars and is not built as a jar of its own.
- `forge`: the Forge 1.20.1 build (ForgeGradle).
- `fabric`: the Fabric 1.20.1 build (Fabric Loom).

Integration code for a third-party mod that exists on several platforms is kept in `shared/<source>/`. Each platform module lists the `shared` directories it compiles in its `build.gradle`.

The repository does **not** include third-party mod jars (they belong to their authors and can't be redistributed). Download them yourself and put them into two folders at the repository root. Any file name works; every jar in the folder is picked up.

Forge 1.20.1 jars go into `libs/`:

| Mod | Version used here |
| --- | --- |
| TACZ | 1.1.7-hotfix2 |
| LR Tactical | 0.4.1 |
| SlashBlade Resharped | 1.9.65 |
| Iron's Spells 'n Spellbooks | 3.16.2, plus Iron's Lib 2.3.0, Caelus 3.2.0, GeckoLib 4.8.4, playerAnimator 1.0.2-rc1, Curios 5.14.1 |
| Ars Nouveau | 4.12.7 |
| Tinkers' Construct | 3.11.2, plus Mantle 1.11.104 |
| Sweet Magic | 1.5.1 |
| Iron's Arms 'n Artifice | 1.1.1 (needs Iron's Lib 2.2.0 or later) |
| FTB Quests | 2001.4.22, plus FTB Library 2001.2.13, FTB Teams 2001.3.2, Architectury 9.2.14 |

Fabric 1.20.1 jars go into `libs-fabric/` (only the files directly in it; the 1.21.1 branch uses the subfolder `libs-fabric/1.21.1/`, so both branches can share one folder):

| Mod | Version used here |
| --- | --- |
| Spell Engine, Spell Power | 1.10.10+1.20.1, 1.6.1+1.20.1 |
| Simply Swords | 1.70.2 |
| Superb Warfare ReFabricated | 1.20.1-0.8.9.2 (build 08a12e7fa2) |
| Hephaestus | 1.20.1-3.6.4.305 |
| SlashBlade: Refabricated | 1.20.1-1.4.0 (Resharped 1.9.65) |
| Cardinal Components API (base, item) | 5.2.3 |

All other dependencies are downloaded from Maven repositories during the build: Fabric API, Cloth Config, Forge Config API Port, Reach Entity Attributes, Mod Menu, the FTB mods, Architectury, Better Combat, TaCZ: Refabricated, playerAnimator, Point Blank and GeckoLib for the fabric module; Spell Engine, Simply Swords, Better Combat, Point Blank, Superb Warfare and Kotlin for Forge for the forge module.

Fabric Loom 1.10, used by this project, refuses to remap jars built with a newer Loom. Spell Engine, Spell Power, Simply Swords, Superb Warfare ReFabricated and Hephaestus in the table above are such jars and need a compile-only copy first:

```bash
python tools/strip_jar.py libs-fabric path/to/downloaded.jar
```

The script writes `<name>-compile.jar`. The copy keeps the classes and `fabric.mod.json`, removes the access widener, nested jars and mixin entries, and drops the Loom lines from the manifest. Such copies are for compiling only and must not be redistributed.

Gradle 8.12.1 (through the wrapper) runs on JDK 21; both modules compile with a JDK 17 toolchain. `org.gradle.java.installations.paths` in `gradle.properties` points to the JDKs on the author's machine; change it to your own JDK paths. Then build:

```bash
./gradlew :forge:build :fabric:build
```

- Forge: `forge/build/libs/AlbionMastery-<version>.jar`. The file without `-slim` is the one to use; it contains the bundled libraries.
- Fabric: `fabric/build/libs/AlbionMastery-fabric-1.20.1-<version>.jar`.

Don't run `clean` and `build` in the same command: the forge build script copies the jars from `libs/` during configuration, and `clean` deletes that copy. Release builds use `--no-build-cache`.

More details for server owners and developers (config, commands, how each source is hooked in) are in [`README-部署说明.md`](README-部署说明.md) (Chinese).

### License and credits

- Licensed under [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/). Full text: [LICENSE](LICENSE). Free to use, modify and include in modpacks; no commercial use; redistributed or modified versions must credit the original author (Roinflam), state what was changed, and use the same license.
- The mastery system is inspired by the Destiny Board of *Albion Online*; the Mastery Rank rules, rank titles and emblem designs are based on the Mastery Rank of *Warframe*. Albion Online is a trademark of Sandbox Interactive GmbH and Warframe is a trademark of Digital Extremes Ltd. This is an unofficial fan-made mod and is not affiliated with or endorsed by them.
- The names of the supported mods belong to their respective authors. This mod contains no code or assets from them; when they are installed it only calls their classes and applies mixins to them at runtime.
- Bundles [Cloth Config API](https://github.com/shedaniel/cloth-config) by shedaniel (GNU LGPLv3), unmodified, as a separate jar-in-jar file (`META-INF/jarjar/` in the Forge jar, `META-INF/jars/` in the Fabric jar), only for the config screen. It keeps its own license and can be replaced with any other compatible build; the LGPLv3 and GPLv3 texts are in [`licenses/`](licenses) and in the jar under `META-INF/licenses/`.
- The Forge jar also bundles [MixinExtras](https://github.com/LlamaLad7/MixinExtras) by LlamaLad7 (MIT), unmodified, as a jar-in-jar file; its license is inside that jar.
- The Fabric jar also bundles the following libraries, unmodified, as separate jar-in-jar files (`META-INF/jars/`):
  - [Forge Config API Port](https://github.com/Fuzss/forgeconfigapiport) by Fuzss, used to read the config files. It is licensed under the Mozilla Public License 2.0; the classes it takes from Forge are under LGPL-2.1-only, and the Night Config library it includes, by TheElectronWill, is under LGPL-3.0. Its source code is available at https://github.com/Fuzss/forgeconfigapiport. The full texts of these licenses (`LICENSE.md` for MPL-2.0, `LICENSE-FORGE.md`, `LICENSE-NIGHT-CONFIG.md`, and the overview `LICENSING.md`) are in the jar under `META-INF/licenses/forgeconfigapiport-fabric/`, copied from the published Forge Config API Port jar at build time.
  - [Reach Entity Attributes](https://github.com/JamiesWhiteShirt/reach-entity-attributes) by JamiesWhiteShirt (MIT), used for the attack range attribute. Its license is in the jar under `META-INF/licenses/reach-entity-attributes/` and in [`fabric/licenses/`](fabric/licenses).

</details>

<details>
<summary><h2>中文</h2></summary>

**阿尔比恩专精**是 Minecraft 1.20.1（Forge、Fabric）的武器专精系统。它会自动找出你已经装的模组里的武器（枪、近战、拔刀剑、法术、弓弩），用哪件武器战斗，哪件武器就升级。专精分三圈：武器来源 → 武器类型 → 单件武器，每一圈都给伤害加成；某个武器类型练到一定程度后，还能选特化，用一种长处换另一种。

### 特色

- **三圈专精**：来源（如 TACZ 枪械）→ 类型（步枪）→ 单件武器。击杀给三圈同样的经验，越往内圈每级要的经验越多。
- **特化**：每个武器类型最多 4 个槽（普通、突破、普通、突破），每个来源都有自己的一套选项，项项有得有失：枪械有射速、开镜时间、后座、散布，剑有攻击距离、背刺，拔刀剑有 SA 伤害、耀魂，法术有法力消耗、冷却、双重施法等等。特化升级时收益和代价按同一比例一起涨。
  - **长期养成**：普通版 Lv1～5，花来源等级给的改装点（段位高了每个来源再多几点）；满级后可以突破到 ★1～★5，花类型等级和满级武器给的突破点。
  - **武器门槛**：第一个槽要单件武器练满才开，段位越高要求越低，整个类型练透了直接免门槛；第 2～4 槽看类型和来源等级。
  - **退点**：随时可以把一个来源的改装点或一个类型的突破点全部退回重配（第一次免费，之后冷却 24 小时）。
  - **三种布局**：左栏槽位、顶部槽位条（默认）、列表 + 详情，顶栏按钮随时切换；鼠标停在卡片上能看每一级的数值表。
  - 槽数、开槽门槛、每级系数和价格、点数来源、段位减免、单件武器的经验 / 伤害倍率都能在配置里改。
- **段位**：账号级的总进度，跟着全部武器的等级总和上涨，有晋升动画，还能看所有段位排成的段位之路。
- **排行榜**：总榜、日榜、周榜、月榜，点进去能看别人的整张专精图和选的特化。
- **防具专精**：穿着的每件防具都从击杀中获得经验，按头盔、胸甲、护腿、靴子分部位。专精按比例放大防具自带的属性（护甲值、韧性、附加的最大生命值等，速度类不放大），提示框在原版属性行后注明加成。防具有自己的特化，叫淬炼，四组共 12 种，全身穿着的防具合并生效。
- **专精之书**：消耗品，分老手级、专家级、大师级、宗师级、禅师级五档。另一只手持武器时使用，为该武器和穿戴的防具提供专精经验；另一只手没有武器时，经验只计入穿戴的防具。专精之书出现在箱子战利品中：前两档见于常见箱子，后三档只出现在指定结构的宝箱里。专精之书只加入游戏和模组自带的战利品表，被数据包改写过的战利品表不会加入专精之书，例如 1.21.1 中开启「村民交易再平衡」实验后的远古城市、沙漠神殿等宝箱。NeoForge 1.21.1 是例外，被改写的战利品表同样会加入专精之书。各档经验（默认 2000 / 4000 / 10000 / 20000 / 40000）和出现的战利品表均可在配置中调整。
- **分阶段等级上限**（默认关闭，供整合包作者使用）：专精等级上限分阶段提高，默认依次为 20 / 40 / 60 / 80 级，全部解锁后恢复为正常的等级上限。管理员用 `/albionmastery cap unlock <玩家>` 为玩家解锁下一阶段，可与任务或首领进度挂钩。击杀、专精之书和指令给予的经验都在当前上限处停止。
- **自动识别武器**：装了什么枪包、刀包就读什么，没装的来源不出现；服主可以在配置里补录或排除物品，也可以按物品标签或用 `*` 通配物品名称整批填写。
- **服务端权威**：所有加成在服务端结算，客户端只显示同步下来的数据。
- **游戏内配置界面**：模组列表 → 阿尔比恩专精 → 配置（Fabric 上经 Mod Menu 打开），配置文件里的每一项都列在里面，带取值范围和说明。

### 支持的平台和来源

1.4.3 共有四个版本：Forge 1.20.1、Fabric 1.20.1、NeoForge 1.21.1、Fabric 1.21.1（1.21.1 的两个版本由 `1.21.1` 分支构建）。所有来源均为可选，可任意组合。下表列出各模组支持的最低版本，「–」表示该模组没有对应平台的版本。

| 来源 | Forge 1.20.1 | Fabric 1.20.1 | NeoForge 1.21.1 | Fabric 1.21.1 |
| --- | --- | --- | --- | --- |
| 原版和其它模组的近战武器、弓弩 | 支持 | 支持 | 支持 | 支持 |
| 原版和其它模组的防具（头盔、胸甲、护腿、靴子） | 支持 | 支持 | 支持 | 支持 |
| TACZ（枪械） | 1.1.4 | TaCZ: Refabricated，对应 TACZ 1.2.0 | 1.1.6 | TaCZ: Refabricated，对应 TACZ 1.2.0 |
| LR Tactical（TACZ 近战附属） | 0.2.4 | – | 0.4.3 | – |
| 拔刀剑 SlashBlade Resharped 及其附属 | 1.4.44 | SlashBlade: Refabricated，对应 Resharped 1.9.65 | 2.0.2 | SlashBlade: Refabricated，对应 Resharped 2.0.5 |
| 铁魔法 Iron's Spells 'n Spellbooks | 3.4.0.1 | – | 3.8.0 | – |
| Iron的武备与巧械 Iron's Arms 'n Artifice（枪械） | 1.1.0 | – | 1.1.1 | – |
| 新生魔艺 Ars Nouveau | 4.12 | – | 5.13 | – |
| 匠魂 Tinkers' Construct | 不限版本 | Hephaestus 3.6.4 | – | – |
| 甜蜜魔法 Sweet Magic | 不限版本 | – | – | – |
| 法术引擎 Spell Engine（法术和武器技能） | 1.10 | 1.10 | 1.10 | 1.10 |
| 简易刀剑 Simply Swords | 不限版本 | 不限版本 | 不限版本 | 不限版本 |
| Point Blank（枪械） | 1.9.6 | 1.11.1 | 2.2.0 | 2.2.0 |
| 卓越前线 Superb Warfare（枪械） | 0.8.9 | Superb Warfare ReFabricated 0.8.9 | 0.8.9 | Superb Warfare ReFabricated 0.8.9 |
| 更好的战斗 Better Combat（适配，不单列来源） | 1.7.3 | 1.7.3 | 2.1.0 | 2.1.0 |
| FTB 任务 FTB Quests（「专精段位」任务） | 2001.4 | 2001.4 | 2101.1.38 | 2101.1.38 |

- 已安装的模组低于最低版本时，游戏照常启动，只是不启用该来源；服务端日志记一条警告，管理员进服时聊天栏提示一次。
- 卓越前线：伤害加成和经验从 0.8.9 起生效；射速、换弹、拉栓、弹匣、散布这类手感特化需要 0.8.9.2。
- 更好的战斗不提供武器。安装后，一次横扫命中的每个目标都计入专精，副手攻击计入副手武器。
- 四个版本都能读取彼此的专精数据，同一个存档在 Forge、NeoForge、Fabric 之间切换不会丢失进度，前提是两边都是 1.2.0 及以上。换回 1.1.x 之前请备份 `playerdata`：旧版读不出 Fabric 版保存的数据，也会丢弃 1.2.0 新增来源的特化。

### 怎么用

- 按 **B** 打开专精界面（可在按键设置里改）。拖动平移、滚轮缩放、点节点看详情。
- 管理员输入 `/albionmastery help` 查看管理和调试指令。

### 运行需求

| 版本 | 加载器 | 其它前置 |
| --- | --- | --- |
| Minecraft 1.20.1，Forge | Forge 47.x | – |
| Minecraft 1.20.1，Fabric | Fabric Loader 0.16.14 及以上 | Fabric API 0.92.6 及以上 |
| Minecraft 1.21.1，NeoForge | NeoForge 21.1.265 及以上 | – |
| Minecraft 1.21.1，Fabric | Fabric Loader 0.16.14 及以上 | Fabric API 0.116.0 及以上 |

服务端和客户端都要装，且两端须为同一版本。各版本都内嵌了 Cloth Config；Fabric 版另内嵌 Forge Config API Port，1.20.1 Fabric 版还内嵌 Reach Entity Attributes。Fabric 上的配置界面经 Mod Menu 打开，Mod Menu 为可选。

部分来源模组对 Fabric Loader 的要求高于本模组。按实测的版本：

- 1.20.1：TaCZ: Refabricated 1.0.1、Hephaestus 3.6.4.305、Superb Warfare ReFabricated 0.8.9.2 需要 0.17.2 及以上。
- 1.21.1：TaCZ: Refabricated 1.0.1、SlashBlade: Refabricated 1.5.1、Superb Warfare ReFabricated 0.8.9.2 需要 0.17.2 及以上；Point Blank 2.2.0 需要 0.18.4 及以上；Superb Warfare ReFabricated 的前置 Fabric Language Kotlin 1.14.2 需要 0.19.5 及以上。

### 从源码构建

项目分三个 Gradle 模块：

- `common`：不依赖模组加载器的代码，编进两个 jar，本身不单独出 jar。
- `forge`：Forge 1.20.1 版（ForgeGradle）。
- `fabric`：Fabric 1.20.1 版（Fabric Loom）。

多个平台都有的第三方模组，其接入代码放在 `shared/<来源>/`，各平台模块在自己的 `build.gradle` 里列出要编进的 `shared` 目录。

仓库里**不带**第三方模组的 jar（版权归各自作者，不能随源码再分发）。请自行下载，放进仓库根目录下的两个文件夹。文件名随意，构建脚本会扫描整个文件夹。

Forge 1.20.1 版 jar 放进 `libs/`：

| 模组 | 本仓库用的版本 |
| --- | --- |
| TACZ | 1.1.7-hotfix2 |
| LR Tactical | 0.4.1 |
| 拔刀剑 SlashBlade Resharped | 1.9.65 |
| 铁魔法 Iron's Spells 'n Spellbooks | 3.16.2，以及 Iron's Lib 2.3.0、Caelus 3.2.0、GeckoLib 4.8.4、playerAnimator 1.0.2-rc1、Curios 5.14.1 |
| 新生魔艺 Ars Nouveau | 4.12.7 |
| 匠魂 Tinkers' Construct | 3.11.2，以及 Mantle 1.11.104 |
| 甜蜜魔法 Sweet Magic | 1.5.1 |
| Iron的武备与巧械 Iron's Arms 'n Artifice | 1.1.1（要 Iron's Lib 2.2.0 及以上） |
| FTB 任务 FTB Quests | 2001.4.22，以及 FTB Library 2001.2.13、FTB Teams 2001.3.2、Architectury 9.2.14 |

Fabric 1.20.1 版 jar 放进 `libs-fabric/`（只读该文件夹下直接放的文件；1.21.1 分支用子文件夹 `libs-fabric/1.21.1/`，两个分支可以共用同一个 `libs-fabric/`）：

| 模组 | 本仓库用的版本 |
| --- | --- |
| 法术引擎 Spell Engine、Spell Power | 1.10.10+1.20.1、1.6.1+1.20.1 |
| 简易刀剑 Simply Swords | 1.70.2 |
| 卓越前线 Superb Warfare ReFabricated | 1.20.1-0.8.9.2（构建号 08a12e7fa2） |
| 匠魂 Hephaestus | 1.20.1-3.6.4.305 |
| 拔刀剑 SlashBlade: Refabricated | 1.20.1-1.4.0（对应 Resharped 1.9.65） |
| Cardinal Components API（base、item） | 5.2.3 |

其余依赖在构建时从 Maven 仓库自动下载：fabric 模块用的 Fabric API、Cloth Config、Forge Config API Port、Reach Entity Attributes、Mod Menu、FTB 系列、Architectury、更好的战斗、TaCZ: Refabricated、playerAnimator、Point Blank、GeckoLib；forge 模块用的法术引擎、简易刀剑、更好的战斗、Point Blank、卓越前线、Kotlin for Forge。

本项目使用的 Fabric Loom 1.10 不接受由更新版本 Loom 构建的 jar。上表中的法术引擎、Spell Power、简易刀剑、卓越前线 ReFabricated、Hephaestus 属于这种情况，需要先生成只供编译用的副本：

```bash
python tools/strip_jar.py libs-fabric 下载的jar路径
```

脚本输出 `<原名>-compile.jar`：保留类文件和 `fabric.mod.json`，去掉访问扩展器、内嵌 jar 和 Mixin 登记，并删除清单中与 Loom 相关的几行。这类副本只用于编译，不得再分发。

Gradle 8.12.1（经 wrapper）运行在 JDK 21 上，两个模块都用 JDK 17 工具链编译。`gradle.properties` 中的 `org.gradle.java.installations.paths` 写的是作者本机的 JDK 路径，请改成自己的路径。然后构建：

```bash
./gradlew :forge:build :fabric:build
```

- Forge 版：`forge/build/libs/AlbionMastery-<版本>.jar`。不带 `-slim` 的那个才是发布用的，里面带有内嵌库。
- Fabric 版：`fabric/build/libs/AlbionMastery-fabric-1.20.1-<版本>.jar`。

`clean` 和 `build` 不要放在同一次命令里跑：forge 模块的构建脚本在配置阶段从 `libs/` 复制依赖，`clean` 会把复制的那份删掉。出发布包时加 `--no-build-cache`。

给服主和开发者的详细说明（配置、指令、各来源怎么接入）见 [`README-部署说明.md`](README-部署说明.md)。

### 许可与声明

- 本模组采用 [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/deed.zh-hans)（知识共享 署名-非商业性使用-相同方式共享 4.0 国际）协议，全文见 [LICENSE](LICENSE)：可以免费使用、修改、加入整合包；不得用于商业用途；转载或发布修改版需署名原作者 Roinflam、注明改动，并沿用同一协议。
- 专精玩法的灵感来自《阿尔比恩 Online》（Albion Online）的命运之板；段位的规则、称号和徽章造型参考《星际战甲》（Warframe）的精通段位。Albion Online 是 Sandbox Interactive GmbH 的商标，Warframe 是 Digital Extremes Ltd. 的商标。本模组为非官方同人作品，与它们无关联，也未获其认可。
- 文中提到的各个模组名称归其作者所有。本模组不含它们的任何代码或素材，只在它们装着时于运行期调用其类、对其应用 Mixin。
- 内嵌 shedaniel 的 [Cloth Config API](https://github.com/shedaniel/cloth-config)（GNU LGPLv3），未作修改，以独立 jar-in-jar 文件的形式提供（Forge 版位于 `META-INF/jarjar/`，Fabric 版位于 `META-INF/jars/`），只用于配置界面；它沿用自己的许可证，可自行替换为其它兼容版本；LGPLv3 和 GPLv3 全文见 [`licenses/`](licenses)，jar 里在 `META-INF/licenses/`。
- Forge 版另内嵌 LlamaLad7 的 [MixinExtras](https://github.com/LlamaLad7/MixinExtras)（MIT），未作修改，以 jar-in-jar 文件的形式提供，许可证在该 jar 内。
- Fabric 版另内嵌以下库，均未作修改，以独立 jar-in-jar 文件的形式提供（位于 `META-INF/jars/`）：
  - Fuzss 的 [Forge Config API Port](https://github.com/Fuzss/forgeconfigapiport)，用于读取配置文件。它采用 Mozilla Public License 2.0（MPL-2.0），其中取自 Forge 的类采用 LGPL-2.1-only，附带的 Night Config 由 TheElectronWill 编写，采用 LGPL-3.0。源码地址：https://github.com/Fuzss/forgeconfigapiport 。上述许可证全文（MPL-2.0 为 `LICENSE.md`，另有 `LICENSE-FORGE.md`、`LICENSE-NIGHT-CONFIG.md` 和总览 `LICENSING.md`）在 jar 的 `META-INF/licenses/forgeconfigapiport-fabric/` 下，构建时从 Forge Config API Port 的发布 jar 中原样取出。
  - JamiesWhiteShirt 的 [Reach Entity Attributes](https://github.com/JamiesWhiteShirt/reach-entity-attributes)（MIT），用于攻击距离属性。许可证在 jar 的 `META-INF/licenses/reach-entity-attributes/` 下，仓库里见 [`fabric/licenses/`](fabric/licenses)。

</details>
