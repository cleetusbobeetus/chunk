package com.chunkchange.phone;

import com.chunkchange.ChunkChange;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Server -> client: LIVE chat lines for the phone, the same feed as the FREEFALL dropper phone (shooterkit:phone).
 * op 0 = full history (sent on join), 1 = append, 2 = clear. kind 0 chat, 1 gift, 2 follow.
 */
public record PhoneLinesPayload(byte op, List<Line> lines) implements CustomPacketPayload {
    public static final byte FULL = 0, APPEND = 1, CLEAR = 2;
    public static final byte CHAT = 0, GIFT = 1, FOLLOW = 2;
    public static final int MAX_LINES = 300;

    public record Line(byte kind, String user, String text, int coins) { }

    public static final CustomPacketPayload.Type<PhoneLinesPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "phone_lines"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PhoneLinesPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeByte(p.op());
                int n = Math.min(p.lines().size(), MAX_LINES);
                buf.writeVarInt(n);
                for (int i = p.lines().size() - n; i < p.lines().size(); i++) {
                    Line l = p.lines().get(i);
                    buf.writeByte(l.kind());
                    buf.writeUtf(l.user(), 64);
                    buf.writeUtf(l.text(), 256);
                    buf.writeVarInt(Math.max(0, l.coins()));
                }
            },
            buf -> {
                byte op = buf.readByte();
                int n = Math.min(buf.readVarInt(), MAX_LINES);
                List<Line> lines = new ArrayList<>(n);
                for (int i = 0; i < n; i++) {
                    byte kind = buf.readByte();
                    String user = PhoneText.clean(buf.readUtf(64), PhoneText.MAX_NAME);
                    String text = PhoneText.clean(buf.readUtf(256), PhoneText.MAX_TEXT);
                    lines.add(new Line(kind, user, text, buf.readVarInt()));
                }
                return new PhoneLinesPayload(op, lines);
            });

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
