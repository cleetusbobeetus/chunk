package com.chunkchange.alert;

import com.chunkchange.ChunkChange;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> client: one username alert ({"type":"alert",...}) or {"type":"clear"}, as JSON. */
public record AlertPayload(String json) implements CustomPacketPayload {
    public static final int MAX = 16_000;

    public static final CustomPacketPayload.Type<AlertPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "alert"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AlertPayload> CODEC =
            StreamCodec.of((buf, p) -> buf.writeUtf(p.json(), MAX), buf -> new AlertPayload(buf.readUtf(MAX)));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
