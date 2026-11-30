package com.flameforge.albionmastery.entry.neoforge;

import com.flameforge.albionmastery.AlbionMastery;
import com.flameforge.albionmastery.client.MasteryAttributeHandler;
import com.flameforge.albionmastery.client.MasteryTooltipHandler;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

/**
 * 物品提示框和属性栏的 NeoForge 订阅，转调 {@link MasteryTooltipHandler}、{@link MasteryAttributeHandler}。
 */
@EventBusSubscriber(modid = AlbionMastery.MOD_ID, value = Dist.CLIENT)
public final class NeoForgeClientItemEvents {

    private static final MasteryAttributeHandler.ModifierAccess<ItemAttributeModifierEvent> EVENT_ACCESS =
            new MasteryAttributeHandler.ModifierAccess<>() {
                @Override
                public List<ItemAttributeModifiers.Entry> entries(ItemAttributeModifierEvent target) {
                    return target.getModifiers();
                }

                @Override
                public void add(ItemAttributeModifierEvent target, Holder<Attribute> attribute,
                                AttributeModifier modifier, EquipmentSlotGroup slot) {
                    target.addModifier(attribute, modifier, slot);
                }

                @Override
                public void replace(ItemAttributeModifierEvent target, Holder<Attribute> attribute,
                                    AttributeModifier modifier, EquipmentSlotGroup slot) {
                    target.replaceModifier(attribute, modifier, slot);
                }
            };

    private NeoForgeClientItemEvents() {
    }

    @SubscribeEvent
    public static void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        MasteryAttributeHandler.rewrite(event.getItemStack(), event, EVENT_ACCESS);
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        MasteryTooltipHandler.appendTooltip(event.getItemStack(), event.getToolTip());
    }
}
