package com.flameforge.albionmastery.mixin.fabric;

import com.flameforge.albionmastery.entry.AmEntry;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Forge 的 ArrowLooseEvent：两端都发、只对玩家，在真正射出之前
@Mixin(BowItem.class)
public abstract class BowItemMixin {

    @Inject(method = "releaseUsing", at = @At("HEAD"))
    private void albionmastery$arrowLoose(ItemStack stack, Level level, LivingEntity shooter, int timeLeft,
                                          CallbackInfo ci) {
        if (shooter instanceof Player player) {
            AmEntry.onArrowLoose(player, stack);
        }
    }
}
