package com.chunkchange.phone;

import com.chunkchange.ChunkChange;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> client: a premium gift for the phone card (display text only). action = gameplay action it fired ("" if none). */
public record PhoneCallPayload(String user, String gift, int count, long coins, String action) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PhoneCallPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "phone_call"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PhoneCallPayload> CODEC = StreamCodec.of(
            (buf, p) -> { buf.writeUtf(p.user(), 64); buf.writeUtf(p.gift(), 64); buf.writeVarInt(p.count());
                          buf.writeVarLong(p.coins()); buf.writeUtf(p.action(), 64); },
            buf -> new PhoneCallPayload(
                    PhoneText.clean(buf.readUtf(64), PhoneText.MAX_NAME),
                    PhoneText.clean(buf.readUtf(64), 40),
                    Math.max(1, buf.readVarInt()), Math.max(0, buf.readVarLong()),
                    PhoneText.clean(buf.readUtf(64), 40)));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
}
