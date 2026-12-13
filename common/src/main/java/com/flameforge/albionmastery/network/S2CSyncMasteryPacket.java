package com.flameforge.albionmastery.network;

import com.flameforge.albionmastery.AMIds;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecRules;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.spec.SpecPoints;
import com.flameforge.albionmastery.mastery.spec.Specialization;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;

public class S2CSyncMasteryPacket implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<S2CSyncMasteryPacket> TYPE =
            new CustomPacketPayload.Type<>(AMIds.of("sync_mastery"));

    private static final int MAX_ENTRIES = 20000;

    private final MasteryConfig.Snapshot snapshot;

    private final Map<String, WeaponSync> weapons;

    private final Map<String, Long> types;

    private final Map<String, Long> overalls;

    private final Map<String, String> specializations;

    private static final int MAX_SPECIALIZATION_ENTRIES = 4096;

    // 武器键上限 256，再加第二栏的后缀
    private static final int MAX_SPEC_KEY = 300;

    private final double studyMultiplier;

    private final SpecProgress progress;

    private final int capStage;

    public S2CSyncMasteryPacket(MasteryConfig.Snapshot snapshot,
                                Map<String, WeaponSync> weapons,
                                Map<String, Long> types,
                                Map<String, Long> overalls,
                                Map<String, String> specializations,
                                double studyMultiplier,
                                SpecProgress progress,
                                int capStage) {
        this.capStage = capStage;
        this.progress = progress;
        this.snapshot = snapshot;
        this.weapons = weapons;
        this.types = types;
        this.overalls = overalls;
        this.specializations = specializations;
        this.studyMultiplier = studyMultiplier;
    }

    public static S2CSyncMasteryPacket of(MasteryData data, MasteryConfig.Snapshot snapshot) {
        Map<String, WeaponSync> weapons = new HashMap<>();
        for (Map.Entry<String, MasteryData.WeaponRecord> entry : data.getWeaponsView().entrySet()) {
            MasteryData.WeaponRecord record = entry.getValue();
            if (record.xp > 0L) {
                weapons.put(entry.getKey(), new WeaponSync(record.xp,
                        record.typeKey == null ? "" : record.typeKey));
            }
        }
        // 退点冷却发「还剩多少毫秒」而不是服务端的时刻：两边系统时间不一定对得上
        long now = System.currentTimeMillis();
        Map<String, Long> respec = new HashMap<>();
        for (String pool : data.getRespecTimesView().keySet()) {
            long remaining = SpecPoints.respecRemainingMillis(data, pool, snapshot.specRules, now);
            if (remaining > 0L) {
                respec.put(pool, remaining);
            }
        }
        Map<String, Map<String, Integer>> breakthroughs = new HashMap<>();
        data.getBreakthroughsView().forEach((type, perType) -> breakthroughs.put(type, new HashMap<>(perType)));
        return new S2CSyncMasteryPacket(snapshot, weapons,
                toXpMap(data.getTypesView()), toXpMap(data.getOverallsView()),
                new HashMap<>(data.getSpecializationsView()), data.getStudyMultiplier(),
                new SpecProgress(new HashMap<>(data.getSpecLevelsView()), breakthroughs, respec),
                data.getCapStage());
    }

    private static Map<String, Long> toXpMap(Map<String, MasteryData.Entry> source) {
        Map<String, Long> map = new HashMap<>();
        for (Map.Entry<String, MasteryData.Entry> entry : source.entrySet()) {
            if (entry.getValue().xp > 0L) {
                map.put(entry.getKey(), entry.getValue().xp);
            }
        }
        return map;
    }

    public void encode(FriendlyByteBuf buf) {
        this.snapshot.write(buf);
        buf.writeVarInt(this.weapons.size());
        for (Map.Entry<String, WeaponSync> entry : this.weapons.entrySet()) {
            buf.writeUtf(entry.getKey(), 256);
            buf.writeVarLong(entry.getValue().xp());
            buf.writeUtf(entry.getValue().typeKey(), 256);
        }
        writeMap(buf, this.types);
        writeMap(buf, this.overalls);
        buf.writeVarInt(this.specializations.size());
        for (Map.Entry<String, String> entry : this.specializations.entrySet()) {
            buf.writeUtf(entry.getKey(), MAX_SPEC_KEY);
            buf.writeUtf(entry.getValue(), 128);
        }
        buf.writeDouble(this.studyMultiplier);
        this.progress.write(buf);
        buf.writeVarInt(this.capStage);
    }

    public static S2CSyncMasteryPacket decode(FriendlyByteBuf buf) {
        MasteryConfig.Snapshot snapshot = MasteryConfig.Snapshot.read(buf);

        int size = readSize(buf);
        Map<String, WeaponSync> weapons = new HashMap<>(Math.max(16, size));
        for (int i = 0; i < size; i++) {
            String key = buf.readUtf(256);
            long xp = buf.readVarLong();
            String typeKey = buf.readUtf(256);
            if (xp > 0L && WeaponKeys.isValidWeaponKey(key)) {
                weapons.put(key, new WeaponSync(xp, WeaponKeys.isValidTypeKey(typeKey) ? typeKey : ""));
            }
        }
        Map<String, Long> types = readMap(buf, true);
        Map<String, Long> overalls = readMap(buf, false);

        // 特化选择是按「类型键」存的（type|tacz_gun|rifle 这种），一个来源底下有多少类型就可能有多少条，
        // 所以上限不能按特化枚举的数量封——那样枪械类型一多就会把后面的条目直接截掉
        int specCount = Math.max(0, Math.min(MAX_SPECIALIZATION_ENTRIES, buf.readVarInt()));
        Map<String, String> specializations = new HashMap<>();
        for (int i = 0; i < specCount; i++) {
            String typeKey = buf.readUtf(MAX_SPEC_KEY);
            String specKey = buf.readUtf(128);
            Specialization spec = Specialization.byKey(specKey);
            // 校验同存档读取：键得是合法类型键，特化得属于这个类型所在的来源
            String baseKey = WeaponKeys.specBaseKey(typeKey);
            if (spec != null && (WeaponKeys.isValidTypeKey(baseKey) || WeaponKeys.isValidWeaponKey(baseKey))
                    && spec.sourceId().equals(WeaponKeys.providerOf(baseKey))) {
                specializations.put(typeKey, specKey);
            }
        }
        double study = buf.readDouble();
        if (Double.isNaN(study)) {
            study = 1.0D;
        }
        study = Math.max(0.0D, Math.min(100.0D, study));
        SpecProgress progress = SpecProgress.read(buf);
        int capStage = Math.max(0, Math.min(1000, buf.readVarInt()));
        return new S2CSyncMasteryPacket(snapshot, weapons, types, overalls, specializations, study, progress,
                capStage);
    }

    // 由客户端入口登记，专用服务端上一直是 null
    @FunctionalInterface
    public interface Receiver {
        void accept(MasteryConfig.Snapshot snapshot, Map<String, WeaponSync> weapons, Map<String, Long> types,
                    Map<String, Long> overalls, Map<String, String> specializations, double studyMultiplier,
                    SpecProgress progress, int capStage);
    }

    @Nullable
    private static volatile Receiver receiver;

    public static void setReceiver(@Nullable Receiver value) {
        receiver = value;
    }

    // 只在客户端调用，专用服务端不会加载客户端类
    public static void handle(S2CSyncMasteryPacket packet) {
        Receiver target = receiver;
        if (target != null) {
            target.accept(packet.snapshot, packet.weapons, packet.types, packet.overalls, packet.specializations, packet.studyMultiplier, packet.progress,
                    packet.capStage);
        }
    }

    private static void writeMap(FriendlyByteBuf buf, Map<String, Long> map) {
        buf.writeVarInt(map.size());
        for (Map.Entry<String, Long> entry : map.entrySet()) {
            buf.writeUtf(entry.getKey(), 256);
            buf.writeVarLong(entry.getValue());
        }
    }

    private static Map<String, Long> readMap(FriendlyByteBuf buf, boolean typeKey) {
        int size = readSize(buf);
        Map<String, Long> map = new HashMap<>(Math.max(8, size));
        for (int i = 0; i < size; i++) {
            String key = buf.readUtf(256);
            long xp = buf.readVarLong();
            boolean valid = typeKey ? WeaponKeys.isValidTypeKey(key) : WeaponKeys.isValidOverallKey(key);
            if (xp > 0L && valid) {
                map.put(key, xp);
            }
        }
        return map;
    }

    private static int readSize(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        if (size < 0 || size > MAX_ENTRIES) {
            throw new IllegalArgumentException("AlbionMastery: 同步包条目数非法 " + size);
        }
        return size;
    }

    public record WeaponSync(long xp, String typeKey) {
    }

    public record SpecProgress(Map<String, Integer> levels, Map<String, Map<String, Integer>> breakthroughs,
                               Map<String, Long> respecRemaining) {

        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(this.levels.size());
            this.levels.forEach((key, level) -> {
                buf.writeUtf(key, 128);
                buf.writeVarInt(level);
            });
            int count = 0;
            for (Map<String, Integer> perType : this.breakthroughs.values()) {
                count += perType.size();
            }
            buf.writeVarInt(count);
            this.breakthroughs.forEach((type, perType) -> perType.forEach((key, star) -> {
                buf.writeUtf(type, 256);
                buf.writeUtf(key, 128);
                buf.writeVarInt(star);
            }));
            buf.writeVarInt(this.respecRemaining.size());
            this.respecRemaining.forEach((pool, remaining) -> {
                buf.writeUtf(pool, 256);
                buf.writeVarLong(remaining);
            });
        }

        static SpecProgress read(FriendlyByteBuf buf) {
            int levelCount = readSize(buf);
            Map<String, Integer> levels = new HashMap<>();
            for (int i = 0; i < levelCount; i++) {
                String key = buf.readUtf(128);
                int level = Math.max(0, Math.min(SpecRules.MAX_LEVELS, buf.readVarInt()));
                if (level > 0 && Specialization.byKey(key) != null) {
                    levels.put(key, level);
                }
            }
            int breakCount = readSize(buf);
            Map<String, Map<String, Integer>> breakthroughs = new HashMap<>();
            for (int i = 0; i < breakCount; i++) {
                String type = buf.readUtf(256);
                String key = buf.readUtf(128);
                int star = Math.max(0, Math.min(SpecRules.MAX_LEVELS, buf.readVarInt()));
                if (star > 0 && WeaponKeys.isValidTypeKey(type) && Specialization.byKey(key) != null) {
                    breakthroughs.computeIfAbsent(type, t -> new HashMap<>()).put(key, star);
                }
            }
            int respecCount = readSize(buf);
            Map<String, Long> respec = new HashMap<>();
            for (int i = 0; i < respecCount; i++) {
                String pool = buf.readUtf(256);
                long remaining = buf.readVarLong();
                if (remaining > 0L) {
                    respec.put(pool, remaining);
                }
            }
            return new SpecProgress(levels, breakthroughs, respec);
        }
    }

    @Override
    public CustomPacketPayload.Type<S2CSyncMasteryPacket> type() {
        return TYPE;
    }
}
