import net.fabricmc.mappingio.MappingReader;
import net.fabricmc.mappingio.tree.MappingTree;
import net.fabricmc.mappingio.tree.MemoryMappingTree;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Offline stand-in for the two Loom steps this project needs when Loom itself can't download anything:
 *   applyAw  <in.jar> <out.jar> <file.accesswidener>         widen members in the named Minecraft jar (compile only)
 *   remapAw  <in.accesswidener> <out.accesswidener> <mappings.tiny>   named -> intermediary (shipped in the mod jar)
 * Loom does exactly this during a normal `gradlew build`.
 */
public final class LoomLite {
    record Entry(String kind, String owner, String name, String desc) {}

    public static void main(String[] a) throws Exception {
        switch (a[0]) {
            case "applyAw" -> applyAw(Path.of(a[1]), Path.of(a[2]), parse(Path.of(a[3])));
            case "remapAw" -> remapAw(Path.of(a[1]), Path.of(a[2]), Path.of(a[3]));
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    static List<Entry> parse(Path aw) throws Exception {
        List<Entry> out = new ArrayList<>();
        for (String raw : Files.readAllLines(aw, StandardCharsets.UTF_8)) {
            String l = raw.replaceAll("#.*", "").trim();
            if (l.isEmpty() || l.startsWith("accessWidener")) continue;
            String[] p = l.split("\\s+");
            if (!p[0].equals("accessible") && !p[0].equals("extendable") && !p[0].equals("mutable")) throw new IllegalArgumentException(l);
            out.add(p[1].equals("class") ? new Entry("class", p[2], null, null) : new Entry(p[1], p[2], p[3], p[4]));
        }
        return out;
    }

    static int widen(int access) {
        return (access & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED)) | Opcodes.ACC_PUBLIC;
    }

    static void applyAw(Path in, Path out, List<Entry> entries) throws Exception {
        Set<String> owners = new HashSet<>();
        for (Entry e : entries) owners.add(e.owner() + ".class");
        int[] hits = {0};
        try (ZipInputStream zin = new ZipInputStream(Files.newInputStream(in));
             ZipOutputStream zout = new ZipOutputStream(Files.newOutputStream(out))) {
            ZipEntry ze;
            while ((ze = zin.getNextEntry()) != null) {
                byte[] data = zin.readAllBytes();
                if (owners.contains(ze.getName())) {
                    String owner = ze.getName().substring(0, ze.getName().length() - 6);
                    ClassReader cr = new ClassReader(data);
                    ClassWriter cw = new ClassWriter(0);
                    cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
                        @Override public MethodVisitor visitMethod(int acc, String n, String d, String s, String[] ex) {
                            for (Entry e : entries) if (e.kind().equals("method") && e.owner().equals(owner) && e.name().equals(n) && e.desc().equals(d)) { acc = widen(acc); hits[0]++; }
                            return super.visitMethod(acc, n, d, s, ex);
                        }
                        @Override public FieldVisitor visitField(int acc, String n, String d, String s, Object v) {
                            for (Entry e : entries) if (e.kind().equals("field") && e.owner().equals(owner) && e.name().equals(n) && e.desc().equals(d)) { acc = widen(acc); hits[0]++; }
                            return super.visitField(acc, n, d, s, v);
                        }
                    }, 0);
                    data = cw.toByteArray();
                }
                zout.putNextEntry(new ZipEntry(ze.getName()));
                zout.write(data);
                zout.closeEntry();
            }
        }
        long wanted = entries.stream().filter(e -> !e.kind().equals("class")).count();
        if (hits[0] != wanted) throw new IllegalStateException("access widener matched " + hits[0] + " of " + wanted + " members");
        System.out.println("applyAw: widened " + hits[0] + " members");
    }

    static void remapAw(Path in, Path out, Path tiny) throws Exception {
        MemoryMappingTree tree = new MemoryMappingTree();
        MappingReader.read(tiny, tree);
        int named = tree.getNamespaceId("named"), inter = tree.getNamespaceId("intermediary");
        StringBuilder sb = new StringBuilder("accessWidener v2 intermediary\n");
        for (Entry e : parse(in)) {
            MappingTree.ClassMapping c = tree.getClass(e.owner(), named);
            if (c == null) throw new IllegalStateException("no mapping for class " + e.owner());
            String owner = c.getName(inter);
            if (e.kind().equals("class")) { sb.append("accessible class ").append(owner).append('\n'); continue; }
            MappingTree.MemberMapping m = e.kind().equals("method") ? c.getMethod(e.name(), e.desc(), named) : c.getField(e.name(), e.desc(), named);
            if (m == null) throw new IllegalStateException("no mapping for " + e.owner() + "." + e.name() + e.desc());
            sb.append("accessible ").append(e.kind()).append(' ').append(owner).append(' ')
              .append(m.getName(inter)).append(' ').append(m.getDesc(inter)).append('\n');
        }
        Files.writeString(out, sb.toString(), StandardCharsets.UTF_8);
        System.out.print("remapAw:\n" + sb);
    }
}
