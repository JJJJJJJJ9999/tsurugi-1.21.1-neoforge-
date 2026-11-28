package net.tsurugi.net;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.tsurugi.client.ClientThreats;
import net.tsurugi.suit.SlashHandler;
import net.tsurugi.suit.SuitEvents;
import net.tsurugi.suit.TsurugiSuit;

public final class Network {
    private Network() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");

        r.playToServer(Packets.Slash.TYPE, Packets.Slash.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) SlashHandler.slash(p, m.angle());
        }));

        r.playToServer(Packets.Boost.TYPE, Packets.Boost.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p && TsurugiSuit.isPiloting(p)) SuitEvents.setBoost(p, m.on());
        }));

        r.playToServer(Packets.Cannon.TYPE, Packets.Cannon.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p && TsurugiSuit.isPiloting(p)) SuitEvents.setCannon(p, m.on());
        }));

        r.playToServer(Packets.Toggle.TYPE, Packets.Toggle.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p && TsurugiSuit.hasBriefcase(p)) TsurugiSuit.toggle(p);
        }));

        // Only ever executed on the client; the lambda body is not resolved on a dedicated server.
        r.playToClient(Packets.Threats.TYPE, Packets.Threats.CODEC, (m, ctx) ->
                ctx.enqueueWork(() -> ClientThreats.set(m.ids(), m.cats())));
    }
}
