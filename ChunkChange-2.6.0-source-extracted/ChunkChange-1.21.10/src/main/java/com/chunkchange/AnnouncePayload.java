package com.chunkchange;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> client: text to speak out loud (TTS). */
public record AnnouncePayload(String text) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<AnnouncePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "announce"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AnnouncePayload> CODEC =
            StreamCodec.of((buf, p) -> buf.writeUtf(p.text(), 256), buf -> new AnnouncePayload(buf.readUtf(256)));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
