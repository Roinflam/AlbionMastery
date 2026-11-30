package com.flameforge.albionmastery.compat.spellengine.client;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.client.weapon.IWeaponProvider;
import com.flameforge.albionmastery.client.weapon.WeaponEntry;
import com.flameforge.albionmastery.compat.spellengine.SpellEngineSupport;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.SourceGate;
import com.flameforge.albionmastery.weapon.source.SourceGateRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.registry.SpellRegistry;

import java.util.Comparator;
import java.util.List;

/**
 * 法术清单取自客户端世界里同步来的法术注册表（数据包驱动，进世界后才有），名字和图标照 Spell Engine
 * 自己法术书界面的规则：{@code spell.<命名空间>.<路径>.name}、{@code <命名空间>:textures/spell/<路径>.png}。
 */
public final class SpellEngineProvider implements IWeaponProvider {

    public static final SpellEngineProvider INSTANCE = new SpellEngineProvider();

    private boolean builtWithoutLevel;

    private SpellEngineProvider() {
    }

    @Override
    public String providerId() {
        return WeaponKeys.PROVIDER_SPELL_ENGINE;
    }

    @Override
    public boolean isAvailable() {
        return SourceGate.isEnabled(SourceGateRules.SPELL_ENGINE);
    }

    @Override
    public Component sourceName() {
        return Component.translatable("albionmastery.source." + WeaponKeys.PROVIDER_SPELL_ENGINE);
    }

    @Override
    public void collect(List<WeaponEntry> out) {
        Level level = Minecraft.getInstance().level;
        builtWithoutLevel = level == null;
        if (!isAvailable() || level == null) {
            return;
        }
        List<Holder.Reference<Spell>> spells;
        try {
            spells = SpellRegistry.stream(level)
                    .filter(ref -> ref.value().type == Spell.Type.ACTIVE)
                    .sorted(Comparator.comparing(ref -> ref.key().location().toString()))
                    .toList();
        } catch (Exception | LinkageError exception) {
            AmMod.LOGGER.debug("读取 Spell Engine 法术注册表失败", exception);
            return;
        }
        ItemStack icon = new ItemStack(Items.ENCHANTED_BOOK);
        int sort = 0;
        for (Holder.Reference<Spell> ref : spells) {
            ResourceLocation id = ref.key().location();
            String type = SpellEngineSupport.typeOf(ref.value().school);
            out.add(new WeaponEntry(
                    WeaponKeys.weaponKey(providerId(), id),
                    WeaponKeys.typeKey(providerId(), type),
                    WeaponKeys.overallKey(providerId()),
                    id,
                    id.getNamespace(),
                    Component.translatable("spell." + id.getNamespace() + "." + id.getPath() + ".name"),
                    type,
                    sort++,
                    icon,
                    ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "textures/spell/" + id.getPath() + ".png")));
        }
    }

    // 没进世界时法术表还没同步过来，那时列的是空表，进了世界要重列
    @Override
    public boolean isStale() {
        return builtWithoutLevel && Minecraft.getInstance().level != null;
    }

    @Override
    public Component typeName(String type) {
        String key = "albionmastery.type." + providerId() + "." + type;
        return I18n.exists(key) ? Component.translatable(key) : Component.literal(type);
    }
}
