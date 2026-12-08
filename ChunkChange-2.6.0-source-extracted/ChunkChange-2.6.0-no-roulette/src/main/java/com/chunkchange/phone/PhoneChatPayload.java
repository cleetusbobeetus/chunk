package com.chunkchange.phone;

import com.chunkchange.ChunkChange;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> client: one TikTok LIVE chat line for the phone overlay (display text only). */
public record PhoneChatPayload(String user, String text) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PhoneChatPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "phone_chat"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PhoneChatPayload> CODEC = StreamCodec.of(
            (buf, p) -> { buf.writeUtf(p.user(), 64); buf.writeUtf(p.text(), 256); },
            buf -> new PhoneChatPayload(
                    PhoneText.clean(buf.readUtf(64), PhoneText.MAX_NAME),
                    PhoneText.clean(buf.readUtf(256), PhoneText.MAX_TEXT)));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
