package net.tsurugi.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.tsurugi.TsurugiMod;

public final class Packets {
    private Packets() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(TsurugiMod.MOD_ID, path));
    }

    /** C2S: player clicked with the blade; angle = measured swing direction in degrees. */
    public record Slash(int angle) implements CustomPacketPayload {
        public static final Type<Slash> TYPE = type("slash");
        public static final StreamCodec<FriendlyByteBuf, Slash> CODEC =
                StreamCodec.of((b, m) -> b.writeInt(m.angle), b -> new Slash(b.readInt()));

        @Override
        public Type<Slash> type() {
            return TYPE;
        }
    }

    /** C2S: thruster key state (re-sent every few ticks while held). */
    public record Boost(boolean on) implements CustomPacketPayload {
        public static final Type<Boost> TYPE = type("boost");
        public static final StreamCodec<FriendlyByteBuf, Boost> CODEC =
                StreamCodec.of((b, m) -> b.writeBoolean(m.on), b -> new Boost(b.readBoolean()));

        @Override
        public Type<Boost> type() {
            return TYPE;
        }
    }

    /** C2S: arm cannon trigger state (re-sent every few ticks while held). */
    public record Cannon(boolean on) implements CustomPacketPayload {
        public static final Type<Cannon> TYPE = type("cannon");
        public static final StreamCodec<FriendlyByteBuf, Cannon> CODEC =
                StreamCodec.of((b, m) -> b.writeBoolean(m.on), b -> new Cannon(b.readBoolean()));

        @Override
        public Type<Cannon> type() {
            return TYPE;
        }
    }

    /** C2S: board / disengage keybind. */
    public record Toggle() implements CustomPacketPayload {
        public static final Type<Toggle> TYPE = type("toggle");
        public static final StreamCodec<FriendlyByteBuf, Toggle> CODEC = StreamCodec.unit(new Toggle());

        @Override
        public Type<Toggle> type() {
            return TYPE;
        }
    }

    /** S2C: entity ids + category (see ThreatScanner) the sensors currently flag. */
    public record Threats(int[] ids, byte[] cats) implements CustomPacketPayload {
        public static final Type<Threats> TYPE = type("threats");
        public static final StreamCodec<FriendlyByteBuf, Threats> CODEC = StreamCodec.of(
                (b, m) -> {
                    b.writeVarInt(m.ids.length);
                    for (int i = 0; i < m.ids.length; i++) {
                        b.writeVarInt(m.ids[i]);
                        b.writeByte(m.cats[i]);
                    }
                },
                b -> {
                    int n = b.readVarInt();
                    int[] ids = new int[n];
                    byte[] cats = new byte[n];
                    for (int i = 0; i < n; i++) {
                        ids[i] = b.readVarInt();
                        cats[i] = b.readByte();
                    }
                    return new Threats(ids, cats);
                });

        @Override
        public Type<Threats> type() {
            return TYPE;
        }
    }
}
