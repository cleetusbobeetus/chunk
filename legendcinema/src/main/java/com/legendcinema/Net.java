package com.legendcinema;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: start a movie, stop it, and the blast of a nuke (also sent to everyone near it). */
public final class Net {
    private Net() {}
    static ResourceLocation id(String p) { return ResourceLocation.fromNamespaceAndPath(LegendCinema.ID, p); }

    /** x y z: where it happens (the nuke's target), radius: its crater. */
    public record Play(String movie, String viewer, double x, double y, double z, int radius) implements CustomPacketPayload {
        public static final Type<Play> TYPE = new Type<>(id("play"));
        public static final StreamCodec<FriendlyByteBuf, Play> CODEC = StreamCodec.of((b, p) -> { b.writeUtf(p.movie, 32); b.writeUtf(p.viewer, 64); b.writeDouble(p.x); b.writeDouble(p.y); b.writeDouble(p.z); b.writeVarInt(p.radius); },
                b -> new Play(b.readUtf(32), b.readUtf(64), b.readDouble(), b.readDouble(), b.readDouble(), b.readVarInt()));
        @Override public Type<Play> type() { return TYPE; }
    }
    public record Stop() implements CustomPacketPayload {
        public static final Type<Stop> TYPE = new Type<>(id("stop"));
        public static final StreamCodec<FriendlyByteBuf, Stop> CODEC = StreamCodec.unit(new Stop());
        @Override public Type<Stop> type() { return TYPE; }
    }
    public record Blast(double x, double y, double z, int radius) implements CustomPacketPayload {
        public static final Type<Blast> TYPE = new Type<>(id("blast"));
        public static final StreamCodec<FriendlyByteBuf, Blast> CODEC = StreamCodec.of((b, p) -> { b.writeDouble(p.x); b.writeDouble(p.y); b.writeDouble(p.z); b.writeVarInt(p.radius); },
                b -> new Blast(b.readDouble(), b.readDouble(), b.readDouble(), b.readVarInt()));
        @Override public Type<Blast> type() { return TYPE; }
    }
    /** A game that can receive this one knows TO THE MOON. For now it is an ordinary blast. */
    public record Storm(double x, double y, double z, int radius) implements CustomPacketPayload {
        public static final Type<Storm> TYPE = new Type<>(id("storm"));
        public static final StreamCodec<FriendlyByteBuf, Storm> CODEC = StreamCodec.of((b, p) -> { b.writeDouble(p.x); b.writeDouble(p.y); b.writeDouble(p.z); b.writeVarInt(p.radius); },
                b -> new Storm(b.readDouble(), b.readDouble(), b.readDouble(), b.readVarInt()));
        @Override public Type<Storm> type() { return TYPE; }
    }
    /** Never sent: a game that can receive this one knows the elf's and the leprechaun's nukes, the little thief and the dragon. */
    public record Little() implements CustomPacketPayload {
        public static final Type<Little> TYPE = new Type<>(id("little"));
        public static final StreamCodec<FriendlyByteBuf, Little> CODEC = StreamCodec.unit(new Little());
        @Override public Type<Little> type() { return TYPE; }
    }
    /** Never sent: a game that can receive this one knows the jail and Santa's trapdoor. */
    public record Naughty() implements CustomPacketPayload {
        public static final Type<Naughty> TYPE = new Type<>(id("naughty"));
        public static final StreamCodec<FriendlyByteBuf, Naughty> CODEC = StreamCodec.unit(new Naughty());
        @Override public Type<Naughty> type() { return TYPE; }
    }
    static void register() {
        PayloadTypeRegistry.playS2C().register(Naughty.TYPE, Naughty.CODEC);
        PayloadTypeRegistry.playS2C().register(Little.TYPE, Little.CODEC);
        PayloadTypeRegistry.playS2C().register(Storm.TYPE, Storm.CODEC);
        PayloadTypeRegistry.playS2C().register(Play.TYPE, Play.CODEC);
        PayloadTypeRegistry.playS2C().register(Stop.TYPE, Stop.CODEC);
        PayloadTypeRegistry.playS2C().register(Blast.TYPE, Blast.CODEC);
    }
}
