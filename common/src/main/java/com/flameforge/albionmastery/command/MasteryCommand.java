package com.flameforge.albionmastery.command;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.event.CommonEventHandler;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;

public final class MasteryCommand {

    private static final int PERMISSION_LEVEL = 2;

    private MasteryCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("albionmastery")
                .requires(source -> source.hasPermission(PERMISSION_LEVEL))
                .executes(MasteryCommand::executeHelp)
                .then(Commands.literal("help").executes(MasteryCommand::executeHelp))
                .then(Commands.literal("info").executes(MasteryCommand::executeInfo))
                .then(Commands.literal("addxp")
                        .then(Commands.argument("amount", LongArgumentType.longArg(1L, 1_000_000_000L))
                                .executes(MasteryCommand::executeAddXp)))
                .then(Commands.literal("setlevel")
                        .then(Commands.argument("level", IntegerArgumentType.integer(0, 1000))
                                .executes(context -> executeSetLevel(context, Scope.WEAPON))))
                .then(Commands.literal("settypelevel")
                        .then(Commands.argument("level", IntegerArgumentType.integer(0, 1000))
                                .executes(context -> executeSetLevel(context, Scope.TYPE))))
                .then(Commands.literal("setoveralllevel")
                        .then(Commands.argument("level", IntegerArgumentType.integer(0, 1000))
                                .executes(context -> executeSetLevel(context, Scope.OVERALL))))
                .then(Commands.literal("setall")
                        .then(Commands.argument("level", IntegerArgumentType.integer(0, 1000))
                                .executes(context -> executeSetLevel(context, Scope.ALL))))
                .then(Commands.literal("reset").executes(MasteryCommand::executeReset))

                .then(Commands.literal("give")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.literal("held")
                                        .then(Commands.argument("amount",
                                                        LongArgumentType.longArg(1L, 1_000_000_000L))
                                                .executes(MasteryCommand::executeGiveHeld)))
                                .then(Commands.literal("key")
                                        .then(Commands.argument("weapon", StringArgumentType.string())
                                                .suggests(MasteryCommand::suggestWeaponKeys)
                                                .then(Commands.argument("amount",
                                                                LongArgumentType.longArg(1L, 1_000_000_000L))
                                                        .executes(MasteryCommand::executeGiveKey))))))

                .then(Commands.literal("study")
                        .then(Commands.literal("query")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(MasteryCommand::executeStudyQuery)))
                        .then(Commands.literal("set")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .then(Commands.argument("multiplier",
                                                        DoubleArgumentType.doubleArg(0.0D, 100.0D))
                                                .executes(MasteryCommand::executeStudySet))))
                        .then(Commands.literal("reset")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(MasteryCommand::executeStudyReset))))

                .then(Commands.literal("cap")
                        .then(Commands.literal("query")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(MasteryCommand::executeCapQuery)))
                        .then(Commands.literal("unlock")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(context -> applyCap(context, 1, true))
                                        .then(Commands.argument("stages", IntegerArgumentType.integer(1, 1000))
                                                .executes(context -> applyCap(context,
                                                        IntegerArgumentType.getInteger(context, "stages"), true)))))
                        .then(Commands.literal("set")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .then(Commands.argument("stages", IntegerArgumentType.integer(0, 1000))
                                                .executes(context -> applyCap(context,
                                                        IntegerArgumentType.getInteger(context, "stages"), false))))));
        MasteryAdminCommand.attach(root);
        MasteryRankCommand.attach(root);
        MasteryLeaderboardCommand.attach(root);
        dispatcher.register(root);
    }

    private static final String[][] HELP_ENTRIES = {
            {"/albionmastery info", "command.albionmastery.help_info"},
            {"/albionmastery addxp <数量>", "command.albionmastery.help_addxp"},
            {"/albionmastery setlevel <等级>", "command.albionmastery.help_setlevel"},
            {"/albionmastery settypelevel <等级>", "command.albionmastery.help_settypelevel"},
            {"/albionmastery setoveralllevel <等级>", "command.albionmastery.help_setoveralllevel"},
            {"/albionmastery setall <等级>", "command.albionmastery.help_setall"},
            {"/albionmastery reset", "command.albionmastery.help_reset"},
            {"/albionmastery give <玩家> held <数量>", "command.albionmastery.help_give_held"},
            {"/albionmastery give <玩家> key <武器键> <数量>", "command.albionmastery.help_give_key"},
            {"/albionmastery study query <玩家>", "command.albionmastery.help_study_query"},
            {"/albionmastery study set <玩家> <倍率>", "command.albionmastery.help_study_set"},
            {"/albionmastery study reset <玩家>", "command.albionmastery.help_study_reset"},
            {"/albionmastery cap query <玩家>", "command.albionmastery.help_cap_query"},
            {"/albionmastery cap unlock <玩家> [阶段数]", "command.albionmastery.help_cap_unlock"},
            {"/albionmastery cap set <玩家> <已解锁阶段数>", "command.albionmastery.help_cap_set"},
    };

    private static int executeHelp(CommandContext<CommandSourceStack> context) {
        context.getSource().sendSuccess(() -> Component.translatable(
                "command.albionmastery.help_title").withStyle(ChatFormatting.GOLD), false);
        List<String[]> entries = new ArrayList<>(Arrays.asList(HELP_ENTRIES));
        entries.addAll(Arrays.asList(MasteryAdminCommand.HELP));
        entries.addAll(Arrays.asList(MasteryRankCommand.HELP));
        entries.addAll(Arrays.asList(MasteryLeaderboardCommand.HELP));
        for (String[] entry : entries) {
            Component line = Component.literal(entry[0])
                    .withStyle(style -> style.withColor(ChatFormatting.YELLOW)
                            .withClickEvent(new ClickEvent(
                                    ClickEvent.Action.SUGGEST_COMMAND, entry[0])))
                    .copy()
                    .append(Component.literal("  ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable(entry[1]).withStyle(ChatFormatting.GRAY));
            context.getSource().sendSuccess(() -> line, false);
        }
        return entries.size();
    }

    private static int executeGiveHeld(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, "targets");
        long amount = LongArgumentType.getLong(context, "amount");
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();

        int count = 0;
        for (ServerPlayer target : targets) {
            ResolvedWeapon weapon = WeaponResolver.resolve(
                    target.getItemInHand(InteractionHand.MAIN_HAND));
            if (weapon == null) {
                context.getSource().sendFailure(Component.translatable(
                        "command.albionmastery.target_no_weapon", target.getDisplayName()));
                continue;
            }
            MasteryData data = MasteryHelper.get(target);
            if (data == null) {
                continue;
            }
            // 指令给的经验不乘学习点：写多少进多少，不然管理员自己都算不明白
            MasteryHelper.awardXp(data, weapon, amount, snapshot, false);
            CommonEventHandler.syncFull(target);
            count++;
            context.getSource().sendSuccess(() -> Component.translatable(
                    "command.albionmastery.give", amount, weapon.weaponKey(),
                    target.getDisplayName()).withStyle(ChatFormatting.GOLD), true);
        }
        return count;
    }

    // 只认这名玩家已经有记录的武器：类型键存在武器记录里，没记录就不知道该往哪个类型上加。
    // 让玩家先用一次，或者改用 held。
    private static int executeGiveKey(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, "targets");
        String weaponKey = StringArgumentType.getString(context, "weapon");
        long amount = LongArgumentType.getLong(context, "amount");
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();

        if (!WeaponKeys.isValidWeaponKey(weaponKey)) {
            context.getSource().sendFailure(Component.translatable(
                    "command.albionmastery.bad_key", weaponKey));
            return 0;
        }

        int count = 0;
        for (ServerPlayer target : targets) {
            MasteryData data = MasteryHelper.get(target);
            if (data == null) {
                continue;
            }
            MasteryData.WeaponRecord record = data.getWeaponsView().get(weaponKey);
            String typeKey = record == null ? null : record.typeKey;
            if (typeKey == null) {
                context.getSource().sendFailure(Component.translatable(
                        "command.albionmastery.no_record", target.getDisplayName(), weaponKey));
                continue;
            }
            ResolvedWeapon weapon = ResolvedWeapon.ofKeys(weaponKey, typeKey);
            if (weapon == null) {
                context.getSource().sendFailure(Component.translatable(
                        "command.albionmastery.bad_key", weaponKey));
                continue;
            }
            MasteryHelper.awardXp(data, weapon, amount, snapshot, false);
            CommonEventHandler.syncFull(target);
            count++;
            context.getSource().sendSuccess(() -> Component.translatable(
                    "command.albionmastery.give", amount, weaponKey,
                    target.getDisplayName()).withStyle(ChatFormatting.GOLD), true);
        }
        return count;
    }

    // 不枚举已装枪包里的全部武器：那份清单只有客户端有，服务端拿不到，几百上千条补全也没法用
    private static CompletableFuture<Suggestions> suggestWeaponKeys(
            CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        Set<String> keys = new TreeSet<>();
        try {
            for (ServerPlayer target : EntityArgument.getPlayers(context, "targets")) {
                MasteryData data = MasteryHelper.get(target);
                if (data != null) {
                    keys.addAll(data.getWeaponsView().keySet());
                }
            }
        } catch (Exception ignored) {
            // 补全阶段目标参数可能还没输完，解析失败很正常，退回到只补自己手上那把
        }
        ServerPlayer self = context.getSource().getPlayer();
        if (self != null) {
            ResolvedWeapon held = WeaponResolver.resolve(
                    self.getItemInHand(InteractionHand.MAIN_HAND));
            if (held != null) {
                keys.add(held.weaponKey());
            }
        }
        return SharedSuggestionProvider.suggest(keys, builder);
    }

    private static int executeStudyQuery(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        int count = 0;
        for (ServerPlayer target : EntityArgument.getPlayers(context, "targets")) {
            MasteryData data = MasteryHelper.get(target);
            if (data == null) {
                continue;
            }
            double multiplier = data.getStudyMultiplier();
            context.getSource().sendSuccess(() -> Component.translatable(
                    "command.albionmastery.study_query", target.getDisplayName(),
                    formatMultiplier(multiplier)).withStyle(ChatFormatting.GRAY), false);
            count++;
        }
        return count;
    }

    private static int executeStudySet(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        double multiplier = DoubleArgumentType.getDouble(context, "multiplier");
        return applyStudy(context, multiplier);
    }

    private static int executeStudyReset(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return applyStudy(context, 1.0D);
    }

    private static int executeCapQuery(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        if (!snapshot.levelCapEnabled) {
            context.getSource().sendSuccess(() -> Component.translatable("command.albionmastery.cap_disabled")
                    .withStyle(ChatFormatting.YELLOW), false);
        }
        int count = 0;
        for (ServerPlayer target : EntityArgument.getPlayers(context, "targets")) {
            MasteryData data = MasteryHelper.get(target);
            if (data == null) {
                continue;
            }
            int stage = data.getCapStage();
            context.getSource().sendSuccess(() -> Component.translatable(
                    "command.albionmastery.cap_query", target.getDisplayName(),
                    Math.min(stage, snapshot.levelCapStageCount()),
                    snapshot.levelCapStageCount(), snapshot.levelCap(stage)).withStyle(ChatFormatting.GRAY), false);
            count++;
        }
        return count;
    }

    private static int applyCap(CommandContext<CommandSourceStack> context, int stages, boolean relative)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        if (!snapshot.levelCapEnabled) {
            context.getSource().sendSuccess(() -> Component.translatable("command.albionmastery.cap_disabled")
                    .withStyle(ChatFormatting.YELLOW), false);
        }
        int count = 0;
        for (ServerPlayer target : EntityArgument.getPlayers(context, "targets")) {
            MasteryData data = MasteryHelper.get(target);
            if (data == null) {
                continue;
            }
            int before = snapshot.levelCap(data.getCapStage());
            data.setCapStage(relative ? data.getCapStage() + stages : stages);
            CommonEventHandler.syncFull(target);
            int stage = data.getCapStage();
            int after = snapshot.levelCap(stage);
            if (snapshot.levelCapEnabled && after != before) {
                target.displayClientMessage(Component.translatable(
                        after > before ? "msg.albionmastery.cap_raised" : "msg.albionmastery.cap_lowered", after)
                        .withStyle(ChatFormatting.GOLD), false);
            }
            context.getSource().sendSuccess(() -> Component.translatable(
                    "command.albionmastery.cap_set", target.getDisplayName(),
                    Math.min(stage, snapshot.levelCapStageCount()),
                    snapshot.levelCapStageCount(), after).withStyle(ChatFormatting.GOLD), true);
            count++;
        }
        return count;
    }

    private static int applyStudy(CommandContext<CommandSourceStack> context, double multiplier)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        int count = 0;
        for (ServerPlayer target : EntityArgument.getPlayers(context, "targets")) {
            MasteryData data = MasteryHelper.get(target);
            if (data == null) {
                continue;
            }
            data.setStudyMultiplier(multiplier);
            CommonEventHandler.syncFull(target);
            target.displayClientMessage(Component.translatable(
                            "msg.albionmastery.study_changed", formatMultiplier(multiplier))
                    .withStyle(ChatFormatting.GOLD), false);
            context.getSource().sendSuccess(() -> Component.translatable(
                    "command.albionmastery.study_set", target.getDisplayName(),
                    formatMultiplier(multiplier)).withStyle(ChatFormatting.GOLD), true);
            count++;
        }
        return count;
    }

    private static String percent(double value) {
        return String.format(Locale.ROOT, "%+.2f%%", value * 100.0D);
    }

    private static String formatMultiplier(double multiplier) {
        if (multiplier == Math.rint(multiplier)) {
            return String.valueOf((long) multiplier);
        }
        return String.format(Locale.ROOT, "%.2f", multiplier)
                .replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private enum Scope {
        WEAPON,
        TYPE,
        OVERALL,
        ALL
    }

    private static int executeInfo(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = tryGetPlayer(context);
        if (player == null) {
            return 0;
        }
        ResolvedWeapon weapon = getHeldWeapon(context, player);
        if (weapon == null) {
            return 0;
        }
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return 0;
        }

        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        MasteryHelper.Bonus bonus = MasteryHelper.computeBonus(data, weapon, snapshot);

        // 武器键点一下就复制：单件武器倍率表（weaponXpMultipliers / weaponDamageMultipliers）要填的就是它
        context.getSource().sendSuccess(() -> Component.literal(weapon.weaponKey())
                .withStyle(style -> style.withColor(ChatFormatting.AQUA).withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, weapon.weaponKey()))
                        .withHoverEvent(new net.minecraft.network.chat.HoverEvent(
                                net.minecraft.network.chat.HoverEvent.Action.SHOW_TEXT,
                                Component.translatable("command.albionmastery.info_copy")))), false);
        context.getSource().sendSuccess(() -> Component.translatable(
                "command.albionmastery.info_levels",
                weapon.overallKey(), bonus.overallLevel(),
                weapon.typeKey(), bonus.typeLevel(), bonus.weaponLevel())
                .withStyle(ChatFormatting.GRAY), false);
        context.getSource().sendSuccess(() -> Component.translatable(
                "command.albionmastery.info_bonus",
                percent(bonus.total()), percent(bonus.fromOverall()), percent(bonus.fromType()),
                percent(bonus.fromSelf()), percent(bonus.fromOthers()))
                .withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static int executeAddXp(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = tryGetPlayer(context);
        if (player == null) {
            return 0;
        }
        ResolvedWeapon weapon = getHeldWeapon(context, player);
        if (weapon == null) {
            return 0;
        }
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return 0;
        }

        long amount = LongArgumentType.getLong(context, "amount");
        MasteryHelper.awardXp(data, weapon, amount, MasteryConfig.serverSnapshot(), false);
        CommonEventHandler.syncFull(player);
        context.getSource().sendSuccess(() -> Component.translatable(
                "command.albionmastery.addxp", amount, weapon.weaponKey())
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    private static int executeSetLevel(CommandContext<CommandSourceStack> context, Scope scope) {
        ServerPlayer player = tryGetPlayer(context);
        if (player == null) {
            return 0;
        }
        ResolvedWeapon weapon = getHeldWeapon(context, player);
        if (weapon == null) {
            return 0;
        }
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return 0;
        }

        int level = IntegerArgumentType.getInteger(context, "level");
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        // 三层曲线不同，设等级要各按各的曲线换算所需经验
        if (scope == Scope.WEAPON || scope == Scope.ALL) {
            data.setWeaponXp(weapon.weaponKey(), weapon.typeKey(),
                    snapshot.weaponCurve().totalXpToReach(level), snapshot.weaponCurve(), true);
        }
        if (scope == Scope.TYPE || scope == Scope.ALL) {
            data.setTypeXp(weapon.typeKey(),
                    snapshot.typeCurve().totalXpToReach(level), snapshot.typeCurve(), true);
        }
        if (scope == Scope.OVERALL || scope == Scope.ALL) {
            data.setOverallXp(weapon.overallKey(),
                    snapshot.overallCurve().totalXpToReach(level), snapshot.overallCurve(), true);
        }
        CommonEventHandler.syncFull(player);

        String target = switch (scope) {
            case WEAPON -> weapon.weaponKey();
            case TYPE -> weapon.typeKey();
            case OVERALL -> weapon.overallKey();
            case ALL -> weapon.weaponKey() + " + " + weapon.typeKey() + " + " + weapon.overallKey();
        };
        context.getSource().sendSuccess(() -> Component.translatable(
                "command.albionmastery.setlevel", target, level)
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    private static int executeReset(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = tryGetPlayer(context);
        if (player == null) {
            return 0;
        }
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return 0;
        }
        data.clear();
        CommonEventHandler.syncFull(player);
        context.getSource().sendSuccess(() -> Component.translatable("command.albionmastery.reset")
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    @Nullable
    private static ServerPlayer tryGetPlayer(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("command.albionmastery.player_only"));
        }
        return player;
    }

    @Nullable
    private static ResolvedWeapon getHeldWeapon(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        ResolvedWeapon weapon = WeaponResolver.resolve(player.getItemInHand(InteractionHand.MAIN_HAND));
        if (weapon == null) {
            context.getSource().sendFailure(Component.translatable("command.albionmastery.no_gun"));
        }
        return weapon;
    }
}
