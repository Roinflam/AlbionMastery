package com.flameforge.albionmastery.entry.forge;

import com.flameforge.albionmastery.AlbionMastery;
import com.flameforge.albionmastery.client.MasteryAttributeHandler;
import com.flameforge.albionmastery.client.MasteryTooltipHandler;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Collection;

/**
 * 物品提示框和属性栏的 Forge 订阅，转调 {@link MasteryTooltipHandler}、{@link MasteryAttributeHandler}。
 */
@Mod.EventBusSubscriber(modid = AlbionMastery.MOD_ID, value = Dist.CLIENT)
public final class ForgeClientItemEvents {

    private static final MasteryAttributeHandler.ModifierAccess<ItemAttributeModifierEvent> EVENT_ACCESS =
            new MasteryAttributeHandler.ModifierAccess<>() {
                @Override
                public Collection<AttributeModifier> get(ItemAttributeModifierEvent target, Attribute attribute) {
                    return target.getModifiers().get(attribute);
                }

                @Override
                public void add(ItemAttributeModifierEvent target, Attribute attribute, AttributeModifier modifier) {
                    target.addModifier(attribute, modifier);
                }

                @Override
                public void remove(ItemAttributeModifierEvent target, Attribute attribute,
                                   AttributeModifier modifier) {
                    target.removeModifier(attribute, modifier);
                }
            };

    private ForgeClientItemEvents() {
    }

    @SubscribeEvent
    public static void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        MasteryAttributeHandler.rewrite(event.getItemStack(), event.getSlotType(), event, EVENT_ACCESS);
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        MasteryTooltipHandler.appendTooltip(event.getItemStack(), event.getToolTip());
    }
}
