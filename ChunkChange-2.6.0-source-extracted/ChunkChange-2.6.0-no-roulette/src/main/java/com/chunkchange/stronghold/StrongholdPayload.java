package com.chunkchange.stronghold;

import com.chunkchange.ChunkChange;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server -> client objective tracker state (only real game data). stage = MissionMath stage.
 * x/y/z = target (stronghold start, or portal room centre); a/b depend on the stage:
 * LOCATE a=1 located / 0 not located; PORTAL_ROOM a=1 portal room coords known; ACTIVATE/ENTER_END a=eyes in frames,
 * b=eyes in inventory; CRYSTALS a=destroyed b=total; VICTORY a=play time (s) b=deaths. tik: 0 n/a, 1 connected, 2 disconnected.
 */
public record StrongholdPayload(int stage, int x, int y, int z, int a, int b, int tik) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<StrongholdPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "stronghold"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StrongholdPayload> CODEC = StreamCodec.of(
            (buf, p) -> { buf.writeByte(p.stage()); buf.writeVarInt(p.x()); buf.writeVarInt(p.y()); buf.writeVarInt(p.z());
                          buf.writeVarInt(p.a()); buf.writeVarInt(p.b()); buf.writeByte(p.tik()); },
            buf -> new StrongholdPayload(buf.readByte(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt(), buf.readByte()));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
}
