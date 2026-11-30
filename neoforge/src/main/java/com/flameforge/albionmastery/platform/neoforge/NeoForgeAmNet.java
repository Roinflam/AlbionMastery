package com.flameforge.albionmastery.platform.neoforge;

import com.flameforge.albionmastery.network.NetworkHandler;
import com.flameforge.albionmastery.network.PacketDef;
import com.flameforge.albionmastery.platform.AmNet;
import com.flameforge.albionmastery.platform.Platform;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** 照登记表登记 payload；处理器默认在主线程跑，等同 1.20.1 的 {@code consumerMainThread}。 */
public final class NeoForgeAmNet implements AmNet {

    /** 在模组构造阶段调。 */
    public static void register(IEventBus modBus) {
        modBus.addListener(NeoForgeAmNet::onRegisterPayloads);
    }

    private static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(NetworkHandler.PROTOCOL_VERSION);
        for (PacketDef<?> def : NetworkHandler.PACKETS) {
            add(registrar, def);
        }
    }

    private static <T extends CustomPacketPayload> void add(PayloadRegistrar registrar, PacketDef<T> def) {
        if (def.toClient()) {
            registrar.playToClient(def.type(), def.codec(), (message, context) -> def.handler().accept(message, null));
        } else {
            registrar.playToServer(def.type(), def.codec(), (message, context) -> def.handler().accept(message,
                    context.player() instanceof ServerPlayer sender ? sender : null));
        }
    }

    @Override
    public void sendToServer(Object message) {
        PacketDistributor.sendToServer((CustomPacketPayload) message);
    }

    /**
     * NeoForge 发包前会查对面有没有协商过这个包，没有就抛异常；别的模组用普通 {@link ServerPlayer}
     * 加假连接做的假人也会走登录、重生这些同步，所以先判一下，收不了的直接跳过。
     * 1.20.1 的 SimpleChannel 不查这个，照发不误。
     */
    @Override
    public void sendTo(ServerPlayer player, Object message) {
        CustomPacketPayload payload = (CustomPacketPayload) message;
        if (canReceive(player, payload)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    private static boolean canReceive(ServerPlayer player, CustomPacketPayload message) {
        if (Platform.get().isFakePlayer(player) || player.connection == null) {
            return false;
        }
        try {
            return player.connection.hasChannel(message.type());
        } catch (RuntimeException e) {
            // 自己拼的假连接可能连协商信息都没有，按收不了处理
            return false;
        }
    }
}
