import org.objectweb.asm.*;
import java.nio.file.*;
import java.util.*;

/** Rewrites string constants (LDC) in one class file: LdcPatch in.class out.class old1 new1 [old2 new2 ...]. Fails if an old string is not found. */
public class LdcPatch {
    public static void main(String[] a) throws Exception {
        byte[] in = Files.readAllBytes(Path.of(a[0]));
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 2; i + 1 < a.length; i += 2) map.put(a[i], a[i + 1]);
        Set<String> hit = new HashSet<>();
        ClassReader r = new ClassReader(in);
        ClassWriter w = new ClassWriter(r, 0);
        r.accept(new ClassVisitor(Opcodes.ASM9, w) {
            @Override public MethodVisitor visitMethod(int acc, String n, String d, String s, String[] e) {
                return new MethodVisitor(Opcodes.ASM9, super.visitMethod(acc, n, d, s, e)) {
                    @Override public void visitLdcInsn(Object v) {
                        if (v instanceof String str && map.containsKey(str)) { hit.add(str); v = map.get(str); }
                        super.visitLdcInsn(v);
                    }
                };
            }
        }, 0);
        if (!hit.containsAll(map.keySet())) throw new IllegalStateException("not found: " + map.keySet().stream().filter(k -> !hit.contains(k)).toList());
        Files.write(Path.of(a[1]), w.toByteArray());
        System.out.println("patched " + hit.size() + " constant(s) in " + a[0]);
    }
}
