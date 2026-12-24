package dev.orbitalstrike.client;

import org.lwjgl.stb.STBVorbis;
import org.lwjgl.stb.STBVorbisInfo;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import javax.sound.sampled.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ShortBuffer;

/** Orbital Strike's music from an .ogg (the wav alone is 9.5 MB): decoded piece by piece while it plays, so it starts at once. A .wav still works. */
final class OggMusic extends InputStream {
    private final ByteBuffer file; private long vorbis; private final int channels; private final ShortBuffer pcm; private byte[] out = new byte[0]; private int at;

    static AudioInputStream open(InputStream in) throws IOException, UnsupportedAudioFileException {
        in.mark(4); byte[] head = in.readNBytes(4); in.reset();
        if (!new String(head, java.nio.charset.StandardCharsets.ISO_8859_1).equals("OggS")) return AudioSystem.getAudioInputStream(in);
        byte[] all = in.readAllBytes(); ByteBuffer file = MemoryUtil.memAlloc(all.length); file.put(all).flip();
        try (MemoryStack st = MemoryStack.stackPush()) {
            java.nio.IntBuffer err = st.mallocInt(1); long v = STBVorbis.stb_vorbis_open_memory(file, err, null);
            if (v == 0) { MemoryUtil.memFree(file); throw new IOException("ogg error " + err.get(0)); }
            STBVorbisInfo i = STBVorbis.stb_vorbis_get_info(v, STBVorbisInfo.malloc(st));
            return new AudioInputStream(new OggMusic(file, v, i.channels()), new AudioFormat(i.sample_rate(), 16, i.channels(), true, false), AudioSystem.NOT_SPECIFIED);
        }
    }

    private OggMusic(ByteBuffer file, long vorbis, int channels) { this.file = file; this.vorbis = vorbis; this.channels = channels; pcm = MemoryUtil.memAllocShort(4096 * channels); }

    private boolean more() {
        if (at < out.length) return true;
        if (vorbis == 0) return false;
        pcm.clear(); int n = STBVorbis.stb_vorbis_get_samples_short_interleaved(vorbis, channels, pcm) * channels;
        out = new byte[n * 2]; at = 0;
        for (int i = 0; i < n; i++) { short s = pcm.get(i); out[i * 2] = (byte) s; out[i * 2 + 1] = (byte) (s >> 8); }
        return n > 0;
    }
    @Override public int read() { return more() ? out[at++] & 255 : -1; }
    @Override public int read(byte[] b, int off, int len) { if (len == 0) return 0; if (!more()) return -1; int n = Math.min(len, out.length - at); System.arraycopy(out, at, b, off, n); at += n; return n; }
    @Override public void close() { if (vorbis == 0) return; STBVorbis.stb_vorbis_close(vorbis); vorbis = 0; MemoryUtil.memFree(file); MemoryUtil.memFree(pcm); }
}
