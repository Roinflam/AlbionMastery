package com.flameforge.albionmastery.baseline;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.event.damage.LivingHurtEvent;
import com.flameforge.albionmastery.mastery.MasteryAdmin;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.DamageAttribution;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.flameforge.albionmastery.weapon.source.Attribution;
import com.flameforge.albionmastery.weapon.source.DamageVerdict;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import com.mojang.authlib.GameProfile;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * 解析表和伤害归属表。
 *
 * <p>解析表：武器目录里每件武器造出的物品、再加几件原版物品，各自 resolve / resolveAll 的结果。
 *
 * <p>伤害归属表：伤害类型 × 直接实体 × 主手来源，每格先记 {@code DamageAttribution.weaponFor} 的结果，
 * 再把本模组在 {@code LivingHurtEvent} 上的监听逐个单独调一次（每次重置玩家数据、同一份 10 点伤害），
 * 记它改没改伤害、给哪件武器发了经验；最后整条链按总线次序一起调一次。主手武器、箭上记的武器
 * 事先设到 20 级，让加成看得出来。近战那几行在调用前先发一次本模组的 AttackEntityEvent，
 * 「余伤」那一行不发（模拟横扫扫到的旁边目标）。
 */
final class BaselineDamage {

    private static final float AMOUNT = 10.0F;
    private static final int LEVEL = 20;

    private BaselineDamage() {
    }

    static List<String> resolveTable(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        for (ItemStack stack : vanillaStacks()) {
            out.add(describe(stack) + " => " + WeaponResolver.resolve(stack) + " | all=" + WeaponResolver.resolveAll(stack));
        }
        for (WeaponCatalog.Entry e : WeaponCatalog.all(server)) {
            List<ItemStack> items = e.createItems();
            for (int i = 0; i < items.size(); i++) {
                ItemStack stack = items.get(i);
                out.add("[" + e.weapon().weaponKey() + "#" + i + "] " + describe(stack) + " => "
                        + WeaponResolver.resolve(stack) + " | all=" + WeaponResolver.resolveAll(stack));
            }
        }
        return out;
    }

    /** 同一批样本，近战按刀包拆分开、关各解析一次（解析表只用服务端当前的配置）。 */
    static List<String> resolveSplitTable(MinecraftServer server) {
        List<ItemStack> samples = new ArrayList<>(vanillaStacks());
        for (WeaponCatalog.Entry e : WeaponCatalog.all(server)) {
            samples.addAll(e.createItems());
        }
        List<String> out = new ArrayList<>();
        for (boolean split : new boolean[]{false, true}) {
            for (ItemStack stack : samples) {
                out.add("split=" + split + " " + describe(stack) + " => " + WeaponResolver.resolve(stack, split)
                        + " | all=" + WeaponResolver.resolveAll(stack, split));
            }
        }
        return out;
    }

    private static List<ItemStack> vanillaStacks() {
        return List.of(ItemStack.EMPTY, new ItemStack(Items.STICK), new ItemStack(Items.IRON_SWORD),
                new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_HOE),
                new ItemStack(Items.IRON_SHOVEL), new ItemStack(Items.TRIDENT), new ItemStack(Items.BOW),
                new ItemStack(Items.CROSSBOW), new ItemStack(Items.SHIELD), new ItemStack(Items.FISHING_ROD));
    }

    private static String describe(ItemStack stack) {
        if (stack.isEmpty()) {
            return "empty";
        }
        String id = String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        return stack.isComponentsPatchEmpty() ? id : id + patchOf(stack);
    }

    // 组件补丁按编解码器转成 NBT 再打印：键排好序，不受表的遍历次序影响
    static String patchOf(ItemStack stack) {
        DataComponentPatch patch = stack.getComponentsPatch();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return patch.toString();
        }
        return DataComponentPatch.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE, server.registryAccess()), patch)
                .result().map(Tag::toString).orElse(patch.toString());
    }

    private record Hand(String label, ItemStack stack) {
    }

    private record Kind(String label, boolean swing, Function<Ctx, DamageSource> make) {
    }

    private record Ctx(ServerLevel level, FakePlayer player, LivingEntity victim, ItemStack hand, List<Entity> spawned) {
    }

    static List<String> damageTable(MinecraftServer server) throws Exception {
        return withHitXp(() -> damageRows(server, kinds()));
    }

    /** 主表之外的几种伤害：TACZ 子弹的爆炸、没记武器的箭、铁枪的实体。 */
    static List<String> damageExtTable(MinecraftServer server) throws Exception {
        return withHitXp(() -> damageRows(server, extKinds()));
    }

    private interface Rows {
        List<String> get() throws Exception;
    }

    private static List<String> withHitXp(Rows rows) throws Exception {
        // 默认只按击杀发经验，命中经验看不出谁发的；导出期间按 1 点伤害 1 经验算，导完改回
        double perDamage = MasteryConfig.COMMON.xpPerDamage.get();
        MasteryConfig.COMMON.xpPerDamage.set(1.0D);
        try {
            return rows.get();
        } finally {
            MasteryConfig.COMMON.xpPerDamage.set(perDamage);
        }
    }

    private static List<String> damageRows(MinecraftServer server, List<Kind> kinds) throws Exception {
        ServerLevel level = server.overworld();
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(BaselineData.PLAYER, "am_baseline"));
        player.setPos(0.5, 200, 0.5);
        MasteryData data = Objects.requireNonNull(MasteryHelper.get(player), "no mastery data on fake player");

        List<BaselineListeners.Own> hurt = BaselineListeners.forEvent(LivingHurtEvent.class);
        List<BaselineListeners.Own> attack = BaselineListeners.forEvent(AttackEntityEvent.class);
        List<BaselineListeners.Own> join = BaselineListeners.forEvent(EntityJoinLevelEvent.class);

        List<String> out = new ArrayList<>();
        out.add("# LivingHurtEvent listeners, bus order");
        for (int i = 0; i < hurt.size(); i++) {
            out.add("# L" + i + " = " + hurt.get(i).priority() + " " + hurt.get(i).owner() + " " + hurt.get(i).what());
        }
        out.add("# row: kind | hand | weaponFor | meleeSwing | L<i>: x<amount multiplier> xp[<changed keys>] | chain: ...");

        for (Kind kind : kinds) {
            for (Hand hand : hands(server)) {
                StringBuilder row = new StringBuilder(kind.label() + " | " + hand.label());
                Zombie victim = Objects.requireNonNull(EntityType.ZOMBIE.create(level));
                victim.setPos(1.5, 200, 0.5);
                Ctx ctx = new Ctx(level, player, victim, hand.stack(), new ArrayList<>());
                player.setItemInHand(InteractionHand.MAIN_HAND, hand.stack().copy());
                DamageSource source;
                try {
                    source = kind.make().apply(ctx);
                } catch (Throwable t) {
                    out.add(row + " | n/a (" + t.getClass().getSimpleName() + ": " + t.getMessage() + ")");
                    continue;
                }
                if (source == null) {
                    out.add(row + " | n/a");
                    continue;
                }
                for (Entity e : ctx.spawned()) {
                    invokeAll(join, new EntityJoinLevelEvent(e, level, false));
                }
                ResolvedWeapon verdict = DamageAttribution.weaponFor(player, source);
                VERDICT.add(verdictLine(kind.label() + " | " + hand.label(), source, victim, player));
                row.append(" | ").append(verdict == null ? "-" : verdict.weaponKey())
                        .append(" | ").append(DamageAttribution.isMeleeSwing(player, source) ? "swing" : "-");
                for (int i = 0; i < hurt.size(); i++) {
                    row.append(" | L").append(i).append(": ")
                            .append(once(data, player, victim, source, kind, attack, List.of(hurt.get(i)), verdict));
                }
                row.append(" | chain: ").append(once(data, player, victim, source, kind, attack, hurt, verdict));
                out.add(row.toString());
                ctx.spawned().forEach(Entity::discard);
            }
        }
        data.clear();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return out;
    }

    private static final List<String> VERDICT = new ArrayList<>();

    /** 每一行的裁决：特化认的武器归哪个来源、哪些来源的战斗处理器会动。只有 S1b 之后的代码导得出。 */
    static List<String> verdictTable() {
        List<String> out = new ArrayList<>();
        out.add("# row: kind | hand | attribution provider=weapon | handledBy[...]");
        out.addAll(VERDICT);
        return out;
    }

    private static String verdictLine(String head, DamageSource source, LivingEntity victim, FakePlayer player) {
        Attribution a = DamageVerdict.attribution(source, victim, player);
        List<String> handled = new ArrayList<>();
        for (SourceAdapter adapter : SourceRegistry.adapters()) {
            if (DamageVerdict.handledBy(adapter.providerId(), source, victim, player)) {
                handled.add(adapter.providerId());
            }
        }
        return head + " | " + (a == null ? "-" : a.providerId() + "=" + (a.weapon() == null ? "-" : a.weapon().weaponKey()))
                + " | handledBy" + handled;
    }

    private static String once(MasteryData data, FakePlayer player, LivingEntity victim, DamageSource source, Kind kind,
                               List<BaselineListeners.Own> attack, List<BaselineListeners.Own> listeners,
                               ResolvedWeapon verdict) {
        data.clear();
        List<ResolvedWeapon> levelled = new ArrayList<>(WeaponResolver.resolveAll(player.getMainHandItem()));
        if (verdict != null) {
            levelled.add(verdict);
        }
        for (ResolvedWeapon w : levelled) {
            MasteryAdmin.setWeaponLevel(data, w.weaponKey(), w.typeKey(), LEVEL);
            MasteryAdmin.setTypeLevel(data, w.typeKey(), LEVEL);
            MasteryAdmin.setSourceLevel(data, w.overallKey(), LEVEL);
        }
        data.clearDirty();
        Map<String, Long> before = xpTable(data);
        if (kind.swing()) {
            invokeAll(attack, new AttackEntityEvent(player, victim));
        }
        LivingHurtEvent event = new LivingHurtEvent(victim, source, AMOUNT);
        String error = "";
        try {
            invokeAll(listeners, event);
        } catch (Throwable t) {
            error = " !" + t.getClass().getSimpleName();
        }
        Map<String, Long> after = xpTable(data);
        List<String> changed = new ArrayList<>();
        after.forEach((k, v) -> {
            long d = v - before.getOrDefault(k, 0L);
            if (d != 0L) {
                changed.add(k + "+" + d);
            }
        });
        double mul = event.getAmount() / AMOUNT;
        return (Math.abs(mul - 1.0D) < 1.0E-6D ? "x1" : String.format("x%.4f", mul))
                + (changed.isEmpty() ? "" : " xp" + changed) + (event.isCanceled() ? " canceled" : "") + error;
    }

    private static Map<String, Long> xpTable(MasteryData data) {
        Map<String, Long> m = new TreeMap<>();
        data.getWeaponsView().forEach((k, r) -> m.put("w:" + k, data.getWeaponXp(k)));
        data.getTypesView().keySet().forEach(k -> m.put("t:" + k, data.getTypeXp(k)));
        data.getOverallsView().keySet().forEach(k -> m.put("o:" + k, data.getOverallXp(k)));
        return m;
    }

    private static void invokeAll(List<BaselineListeners.Own> listeners, Event event) {
        for (BaselineListeners.Own l : listeners) {
            l.listener().invoke(event);
        }
    }

    private static List<Hand> hands(MinecraftServer server) {
        List<Hand> hands = new ArrayList<>();
        hands.add(new Hand("empty", ItemStack.EMPTY));
        hands.add(new Hand("stick", new ItemStack(Items.STICK)));
        hands.add(new Hand("iron_sword", new ItemStack(Items.IRON_SWORD)));
        hands.add(new Hand("iron_axe", new ItemStack(Items.IRON_AXE)));
        hands.add(new Hand("trident", new ItemStack(Items.TRIDENT)));
        hands.add(new Hand("bow", new ItemStack(Items.BOW)));
        hands.add(new Hand("crossbow", new ItemStack(Items.CROSSBOW)));
        // 每个非原版来源取武器目录里第一件能造出来的
        Map<String, ItemStack> firstBySource = new LinkedHashMap<>();
        for (WeaponCatalog.Entry e : WeaponCatalog.all(server)) {
            String provider = e.weapon().providerId();
            if (firstBySource.containsKey(provider) || provider.equals("vanilla_melee") || provider.equals("bow")) {
                continue;
            }
            List<ItemStack> items = e.createItems();
            if (!items.isEmpty()) {
                firstBySource.put(provider, items.get(0));
            }
        }
        firstBySource.forEach((provider, stack) -> hands.add(new Hand(provider + "(" + describe(stack) + ")", stack)));
        return hands;
    }

    private static List<Kind> kinds() {
        List<Kind> kinds = new ArrayList<>();
        kinds.add(new Kind("player_attack/direct=player", true, c -> c.level().damageSources().playerAttack(c.player())));
        kinds.add(new Kind("player_attack/direct=player/splash", false, c -> c.level().damageSources().playerAttack(c.player())));
        kinds.add(new Kind("arrow/direct=arrow", false, c -> {
            Arrow arrow = new Arrow(c.level(), c.player(), new ItemStack(Items.ARROW), null);
            c.spawned().add(arrow);
            return c.level().damageSources().arrow(arrow, c.player());
        }));
        kinds.add(new Kind("trident/direct=trident", false, c -> {
            ThrownTrident trident = new ThrownTrident(c.level(), c.player(), new ItemStack(Items.TRIDENT));
            c.spawned().add(trident);
            return c.level().damageSources().trident(trident, c.player());
        }));
        kinds.add(new Kind("thrown/direct=snowball", false, c -> {
            Snowball snowball = new Snowball(c.level(), c.player());
            c.spawned().add(snowball);
            return c.level().damageSources().thrown(snowball, c.player());
        }));
        kinds.add(new Kind("indirect_magic/direct=player", false, c -> c.level().damageSources().indirectMagic(c.player(), c.player())));
        kinds.add(new Kind("thorns/direct=player", false, c -> c.level().damageSources().thorns(c.player())));
        kinds.add(new Kind("explosion/causing=player", false, c -> c.level().damageSources().explosion(null, c.player())));
        kinds.add(new Kind("mob_attack/zombie", false, c -> {
            Zombie other = EntityType.ZOMBIE.create(c.level());
            return c.level().damageSources().mobAttack(other);
        }));
        kinds.add(new Kind("irons_spell/fireball", false, c ->
                SpellDamageSource.source(c.player(), SpellRegistry.FIREBALL_SPELL.get())));
        kinds.add(new Kind("ns:tacz/direct=bullet", false, c -> {
            Entity bullet = entityOf(c, ResourceLocation.fromNamespaceAndPath("tacz", "bullet"));
            if (bullet == null) {
                return null;
            }
            setGunId(bullet, ResourceLocation.fromNamespaceAndPath("tacz", "ak47"));
            return ofNamespace(c, "tacz", bullet);
        }));
        kinds.add(new Kind("player_attack/direct=slashblade_entity", false, c -> {
            Entity blade = firstEntityOf(c, "slashblade");
            if (blade == null) {
                return null;
            }
            return new DamageSource(holder(c, DamageTypes.PLAYER_ATTACK), blade, c.player());
        }));
        return kinds;
    }

    private static List<Kind> extKinds() {
        List<Kind> kinds = new ArrayList<>();
        kinds.add(new Kind("explosion/direct=tacz_bullet", false, c -> {
            Entity bullet = entityOf(c, ResourceLocation.fromNamespaceAndPath("tacz", "bullet"));
            if (bullet == null) {
                return null;
            }
            setGunId(bullet, ResourceLocation.fromNamespaceAndPath("tacz", "ak47"));
            c.spawned().add(bullet);
            return new DamageSource(holder(c, DamageTypes.EXPLOSION), bullet, c.player());
        }));
        kinds.add(new Kind("player_attack/direct=tacz_bullet", false, c -> {
            Entity bullet = entityOf(c, ResourceLocation.fromNamespaceAndPath("tacz", "bullet"));
            if (bullet == null) {
                return null;
            }
            setGunId(bullet, ResourceLocation.fromNamespaceAndPath("tacz", "ak47"));
            c.spawned().add(bullet);
            return new DamageSource(holder(c, DamageTypes.PLAYER_ATTACK), bullet, c.player());
        }));
        // 不经过加入世界的事件，箭上没记武器
        kinds.add(new Kind("arrow/direct=arrow/untagged", false, c ->
                c.level().damageSources().arrow(new Arrow(c.level(), c.player(), new ItemStack(Items.ARROW), null), c.player())));
        kinds.add(new Kind("ns:irons_artifice/direct=irons_artifice_entity", false, c -> {
            Entity e = firstEntityOf(c, "irons_artifice");
            return e == null ? null : ofNamespace(c, "irons_artifice", e);
        }));
        kinds.add(new Kind("explosion/direct=irons_artifice_entity", false, c -> {
            Entity e = firstEntityOf(c, "irons_artifice");
            return e == null ? null : new DamageSource(holder(c, DamageTypes.EXPLOSION), e, c.player());
        }));
        kinds.add(new Kind("ns:ars_nouveau/direct=player", false, c -> ofNamespace(c, "ars_nouveau", c.player())));
        kinds.add(new Kind("ns:irons_spellbooks/direct=player", false, c -> ofNamespace(c, "irons_spellbooks", c.player())));
        kinds.add(new Kind("irons_spell/fireball/direct=arrow", false, c -> {
            Arrow arrow = new Arrow(c.level(), c.player(), new ItemStack(Items.ARROW), null);
            c.spawned().add(arrow);
            return SpellDamageSource.source(arrow, c.player(), SpellRegistry.FIREBALL_SPELL.get());
        }));
        kinds.add(new Kind("generic/no_entity", false, c -> c.level().damageSources().generic()));
        return kinds;
    }

    private static Holder<DamageType> holder(Ctx c, ResourceKey<DamageType> key) {
        return c.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key);
    }

    private static DamageSource ofNamespace(Ctx c, String namespace, Entity direct) {
        Registry<DamageType> reg = c.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        ResourceKey<DamageType> key = reg.registryKeySet().stream()
                .filter(k -> k.location().getNamespace().equals(namespace))
                .min((a, b) -> a.location().compareTo(b.location())).orElse(null);
        if (key == null) {
            return null;
        }
        if (direct != c.player()) {
            c.spawned().add(direct);
        }
        return new DamageSource(reg.getHolderOrThrow(key), direct, c.player());
    }

    private static Entity entityOf(Ctx c, ResourceLocation id) {
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
            return null;
        }
        return BuiltInRegistries.ENTITY_TYPE.get(id).create(c.level());
    }

    private static Entity firstEntityOf(Ctx c, String namespace) {
        return BuiltInRegistries.ENTITY_TYPE.keySet().stream()
                .filter(id -> id.getNamespace().equals(namespace)).sorted()
                .map(id -> {
                    try {
                        return BuiltInRegistries.ENTITY_TYPE.get(id).create(c.level());
                    } catch (Throwable t) {
                        return null;
                    }
                })
                .filter(Objects::nonNull).findFirst()
                .map(e -> {
                    c.spawned().add(e);
                    return e;
                }).orElse(null);
    }

    private static void setGunId(Entity bullet, ResourceLocation gunId) {
        for (Class<?> k = bullet.getClass(); k != null; k = k.getSuperclass()) {
            for (Field f : k.getDeclaredFields()) {
                if (f.getType() == ResourceLocation.class && f.getName().toLowerCase().contains("gun")) {
                    try {
                        f.setAccessible(true);
                        f.set(bullet, gunId);
                        return;
                    } catch (IllegalAccessException ignored) {
                        // 找下一个
                    }
                }
            }
        }
    }
}
