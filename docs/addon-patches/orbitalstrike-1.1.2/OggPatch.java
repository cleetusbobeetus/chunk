import org.objectweb.asm.*;
import java.nio.file.*;
/** StrikeMusic plays music.ogg through OggMusic: OggPatch in.class out.class */
public class OggPatch {
    static int n;
    public static void main(String[] a) throws Exception {
        ClassWriter out = new ClassWriter(0);
        new ClassReader(Files.readAllBytes(Path.of(a[0]))).accept(new ClassVisitor(Opcodes.ASM9, out) {
            @Override public MethodVisitor visitMethod(int f, String name, String d, String s, String[] e) {
                return new MethodVisitor(Opcodes.ASM9, super.visitMethod(f, name, d, s, e)) {
                    @Override public void visitLdcInsn(Object v) { if ("/assets/orbitalstrike/music.wav".equals(v)) { n++; v = "/assets/orbitalstrike/music.ogg"; } super.visitLdcInsn(v); }
                    @Override public void visitMethodInsn(int op, String o, String m, String ds, boolean i) {
                        if (m.equals("getAudioInputStream") && o.endsWith("AudioSystem")) { n++; o = "dev/orbitalstrike/client/OggMusic"; m = "open"; }
                        super.visitMethodInsn(op, o, m, ds, i);
                    }
                };
            }
        }, 0);
        if (n < 1) throw new IllegalStateException("nothing changed"); System.out.println(a[0] + ": " + n);
        Files.write(Path.of(a[1]), out.toByteArray());
    }
}
