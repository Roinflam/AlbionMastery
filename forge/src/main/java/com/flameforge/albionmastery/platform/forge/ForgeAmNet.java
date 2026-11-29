package com.flameforge.albionmastery.platform.forge;

import com.flameforge.albionmastery.network.NetworkHandler;
import com.flameforge.albionmastery.network.PacketDef;
import com.flameforge.albionmastery.platform.AmNet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** 一个 SimpleChannel，判别字节就是登记表里的 id；版本不符由 FML 握手拒绝。 */
public final class ForgeAmNet implements AmNet {

    private final SimpleChannel channel;

    public ForgeAmNet() {
        String version = NetworkHandler.PROTOCOL_VERSION;
        this.channel = NetworkRegistry.newSimpleChannel(NetworkHandler.CHANNEL_ID, () -> version,
                version::equals, version::equals);
        for (PacketDef<?> def : NetworkHandler.PACKETS) {
            add(def);
        }
    }

    private <T> void add(PacketDef<T> def) {
        this.channel.messageBuilder(def.type(), def.id(),
                        def.toClient() ? NetworkDirection.PLAY_TO_CLIENT : NetworkDirection.PLAY_TO_SERVER)
                .encoder(def.encoder())
                .decoder(def.decoder())
                .consumerMainThread((message, context) -> def.handler().accept(message, context.get().getSender()))
                .add();
    }

    @Override
    public void sendToServer(Object message) {
        this.channel.sendToServer(message);
    }

    @Override
    public void sendTo(ServerPlayer player, Object message) {
        this.channel.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
}
