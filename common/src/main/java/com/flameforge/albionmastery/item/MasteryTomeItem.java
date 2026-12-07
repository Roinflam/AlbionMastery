package com.flameforge.albionmastery.item;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryExperienceHook;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class MasteryTomeItem extends Item {

    // 按住右键约每 4 tick 触发一次，不加冷却一组书两三秒就没了
    private static final int USE_COOLDOWN_TICKS = 10;

    private final TomeTier tier;

    public MasteryTomeItem(TomeTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        long xp = MasteryConfig.serverSnapshot().tomeXp(this.tier);
        MasteryExperienceHook.TomeResult result = MasteryExperienceHook.useTome(serverPlayer, hand, xp);
        if (result != MasteryExperienceHook.TomeResult.USED) {
            serverPlayer.displayClientMessage(failMessage(serverPlayer, result).withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }
        serverPlayer.displayClientMessage(Component.translatable("msg.albionmastery.tome.used", xp)
                .withStyle(ChatFormatting.GOLD), true);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.8F, 1.2F);
        player.awardStat(Stats.ITEM_USED.get(this));
        player.getCooldowns().addCooldown(this, USE_COOLDOWN_TICKS);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResultHolder.consume(stack);
    }

    private static net.minecraft.network.chat.MutableComponent failMessage(ServerPlayer player,
                                                                           MasteryExperienceHook.TomeResult result) {
        if (result == MasteryExperienceHook.TomeResult.NO_TARGET) {
            return Component.translatable("msg.albionmastery.tome.no_target");
        }
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        MasteryData data = MasteryHelper.get(player);
        int cap = data == null ? snapshot.maxLevel : snapshot.levelCap(data.getCapStage());
        return cap < snapshot.maxLevel
                ? Component.translatable("msg.albionmastery.tome.capped", cap)
                : Component.translatable("msg.albionmastery.tome.maxed");
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("item.albionmastery.mastery_tome.desc", AmItems.tomeXpForDisplay(this.tier))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.albionmastery.mastery_tome.usage")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
