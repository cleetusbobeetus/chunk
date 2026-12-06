package com.chunkchange;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Server -> client snapshot. Vote details (leading block, tallies) are ONLY filled in for players who
 * are allowed to see the private panel; everyone else receives showPanel=false and empty vote fields.
 */
public record HudStatePayload(
        boolean showPanel,
        int phase,             // VoteRound.Phase ordinal
        int round,
        int msLeft,
        int totalMs,
        String leading,
        String leadingIcon,
        List<Entry> top,
        int voters,
        int queuedJobs,
        String flashName,
        int flashMsLeft,
        int jailMsLeft,
        String jailer,
        boolean showJailPopup,
        int anchor,            // PanelAnchor ordinal
        int hudX, int hudY,
        int jailHudX, int jailHudY,
        float hudScale) implements CustomPacketPayload {

    public record Entry(String name, int count, String icon) {}

    private static final int MAX_STR = 128;
    private static final int MAX_TOP = 10;

    public static final CustomPacketPayload.Type<HudStatePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "hud_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HudStatePayload> CODEC =
            StreamCodec.of(HudStatePayload::write, HudStatePayload::read);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void write(RegistryFriendlyByteBuf buf, HudStatePayload p) {
        buf.writeBoolean(p.showPanel);
        buf.writeVarInt(p.phase);
        buf.writeVarInt(p.round);
        buf.writeInt(p.msLeft);
        buf.writeInt(p.totalMs);
        buf.writeUtf(p.leading, MAX_STR);
        buf.writeUtf(p.leadingIcon, MAX_STR);
        int n = Math.min(MAX_TOP, p.top.size());
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeUtf(p.top.get(i).name(), MAX_STR);
            buf.writeVarInt(p.top.get(i).count());
            buf.writeUtf(p.top.get(i).icon(), MAX_STR);
        }
        buf.writeVarInt(p.voters);
        buf.writeVarInt(p.queuedJobs);
        buf.writeUtf(p.flashName, MAX_STR);
        buf.writeInt(p.flashMsLeft);
        buf.writeInt(p.jailMsLeft);
        buf.writeUtf(p.jailer, MAX_STR);
        buf.writeBoolean(p.showJailPopup);
        buf.writeVarInt(p.anchor);
        buf.writeInt(p.hudX);
        buf.writeInt(p.hudY);
        buf.writeInt(p.jailHudX);
        buf.writeInt(p.jailHudY);
        buf.writeFloat(p.hudScale);
    }

    private static HudStatePayload read(RegistryFriendlyByteBuf buf) {
        boolean show = buf.readBoolean();
        int phase = buf.readVarInt();
        int round = buf.readVarInt();
        int ms = buf.readInt();
        int totalMs = buf.readInt();
        String leading = buf.readUtf(MAX_STR);
        String leadingIcon = buf.readUtf(MAX_STR);
        int n = Math.min(MAX_TOP, buf.readVarInt());
        List<Entry> top = new ArrayList<>();
        for (int i = 0; i < n; i++) top.add(new Entry(buf.readUtf(MAX_STR), buf.readVarInt(), buf.readUtf(MAX_STR)));
        int voters = buf.readVarInt();
        int queued = buf.readVarInt();
        String flash = buf.readUtf(MAX_STR);
        int flashMs = buf.readInt();
        int jailMs = buf.readInt();
        String jailer = buf.readUtf(MAX_STR);
        boolean jailPopup = buf.readBoolean();
        int anchor = buf.readVarInt();
        int hx = buf.readInt(), hy = buf.readInt(), jx = buf.readInt(), jy = buf.readInt();
        float scale = buf.readFloat();
        return new HudStatePayload(show, phase, round, ms, totalMs, leading, leadingIcon, top, voters, queued, flash, flashMs,
                jailMs, jailer, jailPopup, anchor, hx, hy, jx, jy, scale);
    }
}
