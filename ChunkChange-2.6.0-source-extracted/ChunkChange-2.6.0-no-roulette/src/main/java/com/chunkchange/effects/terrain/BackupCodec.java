package com.chunkchange.effects.terrain;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Binary format of an undo backup (pure Java, unit-tested). Written inside a gzip stream that is sync-flushed
 * after every tick, so a crash loses at most the current tick and the rest stays readable.
 * <pre>
 *   int MAGIC, short VERSION, UTF dimension, long strikeId, UTF effect, long createdMillis
 *   repeated: byte 1, UTF blockState           (adds a palette entry)
 *             byte 2, long packedPos, varint i  (original block at pos = palette[i])
 *   byte 0                                      (clean end; missing after a crash)
 * </pre>
 */
public final class BackupCodec {
    static final int MAGIC = 0x43434658; // "CCFX"
    static final short VERSION = 1;

    public record Header(String dimension, long strikeId, String effect, long createdMillis) {}

    public static final class Writer implements AutoCloseable {
        private final DataOutputStream out;
        private final Map<String, Integer> palette = new HashMap<>();
        private long written;

        public Writer(OutputStream raw, Header h) throws IOException {
            out = new DataOutputStream(raw);
            out.writeInt(MAGIC);
            out.writeShort(VERSION);
            out.writeUTF(h.dimension());
            out.writeLong(h.strikeId());
            out.writeUTF(h.effect());
            out.writeLong(h.createdMillis());
        }

        public void write(long pos, String state) throws IOException {
            Integer idx = palette.get(state);
            if (idx == null) {
                idx = palette.size();
                palette.put(state, idx);
                out.writeByte(1);
                out.writeUTF(state);
            }
            out.writeByte(2);
            out.writeLong(pos);
            writeVarInt(out, idx);
            written++;
        }

        public long written() { return written; }

        public void flush() throws IOException { out.flush(); }

        public void finish() throws IOException {
            out.writeByte(0);
            out.flush();
        }

        @Override
        public void close() throws IOException { out.close(); }
    }

    /** Result of reading a backup: header, entries in write order, and whether the file ended cleanly. */
    public record Read(Header header, int entries, boolean complete) {}

    /** Streams every (pos, state) pair to {@code sink}. A truncated file (crash) yields what was saved. */
    public static Read read(InputStream raw, BiConsumer<Long, String> sink) throws IOException {
        DataInputStream in = new DataInputStream(raw);
        if (in.readInt() != MAGIC) throw new IOException("not a ChunkChange effects backup");
        short v = in.readShort();
        if (v != VERSION) throw new IOException("unsupported backup version " + v);
        Header h = new Header(in.readUTF(), in.readLong(), in.readUTF(), in.readLong());
        List<String> palette = new ArrayList<>();
        int n = 0;
        try {
            while (true) {
                int op = in.readByte();
                if (op == 0) return new Read(h, n, true);
                if (op == 1) {
                    palette.add(in.readUTF());
                } else if (op == 2) {
                    long pos = in.readLong();
                    int idx = readVarInt(in);
                    if (idx < 0 || idx >= palette.size()) throw new IOException("corrupt palette index " + idx);
                    sink.accept(pos, palette.get(idx));
                    n++;
                } else {
                    throw new IOException("corrupt record type " + op);
                }
            }
        } catch (EOFException truncated) {
            return new Read(h, n, false);
        }
    }

    static void writeVarInt(DataOutputStream out, int v) throws IOException {
        while ((v & ~0x7F) != 0) {
            out.writeByte((v & 0x7F) | 0x80);
            v >>>= 7;
        }
        out.writeByte(v);
    }

    static int readVarInt(DataInputStream in) throws IOException {
        int v = 0, shift = 0;
        while (true) {
            int b = in.readUnsignedByte();
            v |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return v;
            shift += 7;
            if (shift > 28) throw new IOException("varint too long");
        }
    }
}
