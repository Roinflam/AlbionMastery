package com.flameforge.albionmastery.baseline;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.leaderboard.LeaderboardPeriod;
import com.flameforge.albionmastery.leaderboard.LeaderboardRow;
import com.flameforge.albionmastery.leaderboard.LeaderboardSort;
import com.flameforge.albionmastery.leaderboard.MasteryLeaderboard;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.network.C2SAdminActionPacket;
import com.flameforge.albionmastery.network.C2SRequestLeaderboardPacket;
import com.flameforge.albionmastery.network.C2SRequestPlayerMasteryPacket;
import com.flameforge.albionmastery.network.C2SSelectSpecializationPacket;
import com.flameforge.albionmastery.network.C2SSpecProgressPacket;
import com.flameforge.albionmastery.network.S2CLeaderboardPacket;
import com.flameforge.albionmastery.network.S2CMasteryRankUpPacket;
import com.flameforge.albionmastery.network.S2CPlayerMasteryPacket;
import com.flameforge.albionmastery.network.S2CRankChangePacket;
import com.flameforge.albionmastery.network.S2CSyncMasteryPacket;
import com.flameforge.albionmastery.network.S2CUpdateMasteryPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 11 个包每种若干样本逐个编码：「包名#序号 字节数 SHA-256 往返 [≤4 KB 的十六进制]」。
 * 往返是解码后再编码一次，字节相同记 rt=same。
 *
 * <p>带服务端配置快照的同步包里有 {@code Map.copyOf} 出来的表，JDK 每次启动打乱它的遍历顺序，字节一次一个样；
 * 所以另记 canon：解码出来的对象按字段逐个展开、表按键排好序之后的哈希（展开的全文在 packets/ 下）。
 * 两次导出对比时看 canon，字节哈希只对不带这种表的包有意义。
 */
final class BaselinePackets {

    private static final UUID A = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    private static final UUID B = UUID.fromString("00000000-0000-4000-8000-0000000000b2");

    private BaselinePackets() {
    }

    static List<Object> samples(MinecraftServer server) {
        List<Object> s = new ArrayList<>();
        MasteryData data = BaselineData.sample();
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();

        s.add(S2CSyncMasteryPacket.of(data, snapshot));
        s.add(S2CSyncMasteryPacket.of(new MasteryData(), MasteryConfig.Snapshot.createDefault()));

        Map<String, S2CSyncMasteryPacket.WeaponSync> weapons = new LinkedHashMap<>();
        weapons.put("tacz_gun:tacz:ak47", new S2CSyncMasteryPacket.WeaponSync(1234L, "tacz_gun:rifle"));
        weapons.put("vanilla_melee:minecraft:iron_sword", new S2CSyncMasteryPacket.WeaponSync(5L, "vanilla_melee:sword"));
        Map<String, Long> types = new LinkedHashMap<>();
        types.put("tacz_gun:rifle", 99L);
        Map<String, Long> overalls = new LinkedHashMap<>();
        overalls.put("tacz_gun", 7L);
        s.add(new S2CUpdateMasteryPacket(weapons, types, overalls));
        s.add(new S2CUpdateMasteryPacket(Map.of(), Map.of(), Map.of()));

        s.add(new C2SSelectSpecializationPacket("tacz_gun:rifle", "", 0));
        s.add(new C2SSelectSpecializationPacket("vanilla_melee:sword", "melee_berserk", 1, "vanilla_melee:minecraft:iron_sword", true));
        s.add(new C2SSelectSpecializationPacket("vanilla_melee:sword", "melee_berserk", 0, null, false));

        for (LeaderboardPeriod period : LeaderboardPeriod.values()) {
            for (LeaderboardSort sort : LeaderboardSort.values()) {
                s.add(new C2SRequestLeaderboardPacket(period, sort, period.ordinal() == 0 ? "" : "Steve"));
            }
        }

        LeaderboardRow r1 = new LeaderboardRow(A, "Alex", true, 1_700_000_000_000L, 3, 120, 456_789L, 12, 50, 99_999L, 2, 1, 0);
        LeaderboardRow r2 = new LeaderboardRow(B, "Steve", false, 1_700_000_100_000L, 0, 5, 300L, 1, 5, 300L, 0, 0, 0);
        s.add(S2CLeaderboardPacket.ok(new MasteryLeaderboard.Result(LeaderboardPeriod.values()[0], LeaderboardSort.values()[0],
                List.of(r1, r2), new int[]{1, 2}, 2, r2, 2, "", 2), true));
        s.add(S2CLeaderboardPacket.ok(new MasteryLeaderboard.Result(LeaderboardPeriod.values()[LeaderboardPeriod.values().length - 1],
                LeaderboardSort.values()[LeaderboardSort.values().length - 1], List.of(r1), null, -1, null, 1, "Al", 1), false));
        s.add(S2CLeaderboardPacket.disabled());
        s.add(S2CLeaderboardPacket.tooFast());

        s.add(new C2SRequestPlayerMasteryPacket(A));
        s.addAll(S2CPlayerMasteryPacket.of(A, "Alex", data.serializeNBT()));
        s.add(S2CPlayerMasteryPacket.tooFast(B));
        s.add(S2CPlayerMasteryPacket.notFound(B));

        for (C2SAdminActionPacket.Action action : C2SAdminActionPacket.Action.values()) {
            s.add(new C2SAdminActionPacket(action, "tacz_gun:tacz:ak47", "tacz_gun:rifle", action.ordinal() - 1));
        }
        for (C2SSpecProgressPacket.Action action : C2SSpecProgressPacket.Action.values()) {
            s.add(new C2SSpecProgressPacket(action, "tacz_gun:rifle", "gun_heavy_ammo"));
        }

        s.add(new S2CMasteryRankUpPacket(3, 4, false));
        s.add(new S2CMasteryRankUpPacket(-1, 12, true));
        s.add(new S2CRankChangePacket(A, "Alex", "Steve", 1));
        s.add(new S2CRankChangePacket(B, "Steve", null, 7));
        return s;
    }

    static List<String> export(MinecraftServer server, Path dir) throws Exception {
        List<String> out = new ArrayList<>();
        Map<String, Integer> seq = new LinkedHashMap<>();
        for (Object p : samples(server)) {
            String name = p.getClass().getSimpleName();
            int n = seq.merge(name, 1, Integer::sum);
            byte[] bytes = encode(p);
            Object back = p.getClass().getMethod("decode", FriendlyByteBuf.class)
                    .invoke(null, new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes)));
            String rt = Arrays.equals(bytes, encode(back)) ? "rt=same" : "rt=DIFF";
            String hash = sha(bytes);
            String canon = Canon.dump(back);
            out.add(name + "#" + n + " " + bytes.length + " " + hash + " " + rt
                    + " canon=" + sha(canon.getBytes(StandardCharsets.UTF_8))
                    + (bytes.length <= 4096 ? " " + HexFormat.of().formatHex(bytes) : ""));
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(name + "-" + n + ".canon.txt"), canon, StandardCharsets.UTF_8);
            if (bytes.length > 4096) {
                Files.write(dir.resolve(name + "-" + n + ".bin"), bytes);
            }
        }
        return out;
    }

    private static String sha(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static byte[] encode(Object p) throws ReflectiveOperationException {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        p.getClass().getMethod("encode", FriendlyByteBuf.class).invoke(p, buf);
        byte[] bytes = new byte[buf.readableBytes()];
        buf.readBytes(bytes);
        return bytes;
    }
}
