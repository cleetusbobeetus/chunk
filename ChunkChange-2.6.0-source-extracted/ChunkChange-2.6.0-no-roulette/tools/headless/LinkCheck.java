import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.io.*; import java.net.*; import java.util.*; import java.util.zip.*;
public class LinkCheck {
  static URLClassLoader cl; static Map<String,ClassNode> cache=new HashMap<>();
  static ClassNode node(String n){ if(cache.containsKey(n)) return cache.get(n);
    ClassNode cn=null; try(InputStream in=cl.getResourceAsStream(n+".class")){ if(in!=null){cn=new ClassNode(); new ClassReader(in).accept(cn,ClassReader.SKIP_CODE);} }catch(Exception e){} cache.put(n,cn); return cn; }
  static boolean has(String owner,String name,String desc,boolean field,Set<String> seen){
    if(owner==null||!seen.add(owner)) return false; if(owner.startsWith("[")) return true;
    ClassNode c=node(owner); if(c==null) return false;
    if(field){for(FieldNode f:c.fields) if(f.name.equals(name)&&f.desc.equals(desc)) return true;}
    else {for(MethodNode m:c.methods) if(m.name.equals(name)&&m.desc.equals(desc)) return true;}
    if(has(c.superName,name,desc,field,seen)) return true;
    for(String i:c.interfaces) if(has(i,name,desc,field,seen)) return true; return false; }
  public static void main(String[] a) throws Exception {
    List<URL> urls=new ArrayList<>(); for(String p:a[1].split(":")) if(!p.isEmpty()) urls.add(new File(p).toURI().toURL()); urls.add(new File(a[0]).toURI().toURL());
    cl=new URLClassLoader(urls.toArray(new URL[0]),ClassLoader.getPlatformClassLoader());
    int refs=0,bad=0; Set<String> missing=new TreeSet<>();
    try(ZipFile z=new ZipFile(a[0])){ for(ZipEntry e:Collections.list(z.entries())){ if(!e.getName().endsWith(".class")) continue;
      ClassNode cn=new ClassNode(); new ClassReader(z.getInputStream(e)).accept(cn,0);
      for(MethodNode m:cn.methods) for(AbstractInsnNode in:m.instructions){
        String o=null,n=null,d=null; boolean f=false;
        if(in instanceof MethodInsnNode mi){o=mi.owner;n=mi.name;d=mi.desc;}
        else if(in instanceof FieldInsnNode fi){o=fi.owner;n=fi.name;d=fi.desc;f=true;}
        else if(in instanceof TypeInsnNode ti){ refs++; String t=ti.desc; if(!t.startsWith("[")&&node(t)==null){bad++;missing.add("class "+t);} continue;}
        if(o==null) continue; refs++;
        if(o.startsWith("java/")&&!has(o,n,d,f,new HashSet<>())){ /* jdk via bootstrap */ continue; }
        if(o.startsWith("java/")) continue;
        if(!has(o,n,d,f,new HashSet<>())){bad++; missing.add(cn.name+" -> "+o+"."+n+d);} } } }
    System.out.println("references checked: "+refs+", unresolved: "+bad); missing.forEach(System.out::println);
  }
}
