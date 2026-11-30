package com.flameforge.albionmastery.baseline;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.Specialization;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.compat.BowSupport;
import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 一份内容固定的玩家专精数据：直接序列化的结果、挂到玩家身上随存档写出的那一段（neoforge:attachments 下），
 * 读回再写一遍是否相同，以及箭上记武器的那一小段。二进制原样另存 playerdata.dat。
 */
final class BaselineData {

    static final UUID PLAYER = UUID.fromString("00000000-0000-4000-8000-00000000ba5e");

    private BaselineData() {
    }

    static ResolvedWeapon[] weapons() {
        return new ResolvedWeapon[]{
                ResolvedWeapon.of(WeaponKeys.PROVIDER_TACZ_GUN, ResourceLocation.fromNamespaceAndPath("tacz", "ak47"), "rifle"),
                ResolvedWeapon.of(WeaponKeys.PROVIDER_TACZ_GUN, ResourceLocation.fromNamespaceAndPath("tacz", "m95"), "sniper"),
                ResolvedWeapon.of(WeaponKeys.PROVIDER_VANILLA_MELEE, ResourceLocation.fromNamespaceAndPath("minecraft", "iron_sword"), "sword"),
                ResolvedWeapon.of(WeaponKeys.PROVIDER_BOW, ResourceLocation.fromNamespaceAndPath("minecraft", "bow"), "bow"),
                ResolvedWeapon.of(WeaponKeys.PROVIDER_IRONS_SPELLS, ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "fireball"), "fire"),
                ResolvedWeapon.of(WeaponKeys.PROVIDER_SLASHBLADE, ResourceLocation.fromNamespaceAndPath("slashblade", "yamato"), "katana"),
        };
    }

    static MasteryData sample() {
        MasteryData data = new MasteryData();
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        long xp = 50L;
        for (ResolvedWeapon w : weapons()) {
            MasteryHelper.awardXp(data, w, xp, snapshot, false);
            xp = xp * 7L + 13L;
        }
        ResolvedWeapon gun = weapons()[0];
        ResolvedWeapon sword = weapons()[2];
        data.setSpecialization(gun.typeKey(), 0, Specialization.GUN_HEAVY_AMMO.key());
        data.setSpecialization(gun.typeKey(), 1, Specialization.GUN_EXTENDED_MAG.key());
        data.setSpecLevel(Specialization.GUN_HEAVY_AMMO.key(), 3);
        data.setSpecLevel(Specialization.GUN_EXTENDED_MAG.key(), 1);
        data.setBreakthrough(gun.typeKey(), Specialization.GUN_HEAVY_AMMO.key(), 2);
        data.setBreakthrough(sword.typeKey(), Specialization.GUN_STANDARD.key(), 1);
        data.setRespecAt(gun.overallKey(), 1_700_000_000_000L);
        data.setStudyMultiplier(1.5D);
        data.setRankSeen(4);
        return data;
    }

    static List<String> export(MinecraftServer server, Path out) throws Exception {
        List<String> lines = new ArrayList<>();
        MasteryData data = sample();
        CompoundTag tag = data.serializeNBT();
        lines.add("# MasteryData.serializeNBT");
        lines.add(tag.toString());

        MasteryData back = new MasteryData();
        back.deserializeNBT(tag.copy());
        CompoundTag again = back.serializeNBT();
        lines.add("# roundtrip " + (again.equals(tag) ? "same" : "DIFF"));
        lines.add(again.toString());

        ServerLevel level = server.overworld();
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(PLAYER, "am_baseline"));
        MasteryData attached = MasteryHelper.get(player);
        lines.add("# attached to player: " + (attached != null));
        if (attached != null) {
            attached.copyFrom(data);
            CompoundTag saved = player.saveWithoutId(new CompoundTag());
            CompoundTag caps = saved.getCompound("neoforge:attachments");
            CompoundTag mine = new CompoundTag();
            for (String key : caps.getAllKeys()) {
                if (key.startsWith("albionmastery:")) {
                    mine.put(key, caps.get(key));
                }
            }
            lines.add("# player NBT, neoforge:attachments entries of this mod");
            lines.add(mine.toString());
            attached.clear();
        }

        Arrow arrow = new Arrow(level, 0, 64, 0, new ItemStack(Items.ARROW), null);
        BowSupport.tagArrow(arrow, weapons()[3]);
        lines.add("# arrow persistent data");
        lines.add(arrow.getPersistentData().toString());
        lines.add("# arrow fromArrow " + BowSupport.fromArrow(arrow));

        java.nio.file.Files.createDirectories(out);
        NbtIo.write(tag, out.resolve("playerdata.dat"));
        return lines;
    }
}
