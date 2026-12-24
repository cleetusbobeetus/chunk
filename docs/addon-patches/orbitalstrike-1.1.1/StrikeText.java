import org.objectweb.asm.*;
import java.nio.file.*;
/** Orbital Strike's end texts for a stream: no "deleteWorld is false" in chat, no "TEST: YOUR WORLD IS KEPT" on the end screen. StrikeText in.class out.class <texts to change> */
public class StrikeText {
    static int n;
    static Object t(Object o) {
        if (!(o instanceof String s)) return o;
        String r = s.equals("TEST: YOUR WORLD IS KEPT") ? "" : s.equals("deleteWorld is false") ? "You survived" : s.equals("[Orbital Strike] \u0001: your world was kept.") ? "[Orbital Strike] \u0001. The ground under you is gone." : s;
        if (!r.equals(s)) n++;
        return r;
    }
    public static void main(String[] a) throws Exception {
        ClassReader in = new ClassReader(Files.readAllBytes(Path.of(a[0])));
        ClassWriter out = new ClassWriter(0);
        in.accept(new ClassVisitor(Opcodes.ASM9, out) {
            @Override public MethodVisitor visitMethod(int f, String name, String d, String s, String[] e) {
                return new MethodVisitor(Opcodes.ASM9, super.visitMethod(f, name, d, s, e)) {
                    @Override public void visitLdcInsn(Object v) { super.visitLdcInsn(t(v)); }
                    @Override public void visitInvokeDynamicInsn(String i, String desc, Handle h, Object... args) {
                        for (int k = 0; k < args.length; k++) args[k] = t(args[k]);
                        super.visitInvokeDynamicInsn(i, desc, h, args);
                    }
                };
            }
        }, 0);
        if (n != Integer.parseInt(a[2])) throw new IllegalStateException("changed " + n);
        Files.write(Path.of(a[1]), out.toByteArray());
    }
}
