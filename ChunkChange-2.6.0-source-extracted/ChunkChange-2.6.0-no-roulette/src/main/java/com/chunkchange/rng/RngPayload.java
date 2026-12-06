package com.chunkchange.rng;

import com.chunkchange.ChunkChange;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> client: one RNG overlay instruction as JSON ({"type":"spin",...} or {"type":"stop"}). */
public record RngPayload(String json) implements CustomPacketPayload {
    public static final int MAX = 60_000;

    public static final CustomPacketPayload.Type<RngPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "rng"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RngPayload> CODEC =
            StreamCodec.of((buf, p) -> buf.writeUtf(p.json(), MAX), buf -> new RngPayload(buf.readUtf(MAX)));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
