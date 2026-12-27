import static org.objectweb.asm.Opcodes.*;

import java.nio.file.*;
import java.util.jar.JarFile;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/**
 * Build isolated CPU fixtures from the caller's local jars. Keep Minecraft's two distance tests and
 * Sodium's column loops. Stand in for GPU objects with counters. No fixture enters the mod.
 */
public class RenderFixture {
  static final String AREA = "net/minecraft/client/renderer/ViewArea",
      GRAPH = "net/minecraft/client/renderer/SectionOcclusionGraph";
  static final String SECTION =
      "net/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection";
  static final String MANAGER =
      "net/caffeinemc/mods/sodium/client/render/chunk/RenderSectionManager";
  static final String LEVEL = "net/minecraft/world/level/Level";
  static final String CLIENT = "net/minecraft/client/multiplayer/ClientLevel";
  static Path output;

  static ClassNode read(String jar, String name) throws Exception {
    try (var file = new JarFile(jar)) {
      var node = new ClassNode();
      new ClassReader(file.getInputStream(file.getJarEntry(name + ".class")))
          .accept(node, ClassReader.SKIP_DEBUG);
      return node;
    }
  }

  static MethodNode find(ClassNode node, String name) {
    return node.methods.stream().filter(m -> m.name.equals(name)).findFirst().orElseThrow();
  }

  static ClassWriter start(String name) {
    var w = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    w.visit(V21, ACC_PUBLIC | ACC_SUPER, name, null, "java/lang/Object", null);
    return w;
  }

  static void save(ClassWriter w, String name) throws Exception {
    w.visitEnd();
    Path path = output.resolve(name + ".class");
    Files.createDirectories(path.getParent());
    Files.write(path, w.toByteArray());
  }

  static MethodVisitor method(ClassWriter w, String name, String desc) {
    var m = w.visitMethod(ACC_PUBLIC, name, desc, null, null);
    m.visitCode();
    if (name.equals("<init>")) {
      m.visitVarInsn(ALOAD, 0);
      m.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
    }
    return m;
  }

  static void end(MethodVisitor m, int opcode) {
    m.visitInsn(opcode);
    m.visitMaxs(0, 0);
    m.visitEnd();
  }

  static void field(
      ClassWriter w, MethodVisitor m, String owner, String name, String type, int index) {
    w.visitField(ACC_PUBLIC | ACC_FINAL, name, type, null, null).visitEnd();
    m.visitVarInsn(ALOAD, 0);
    m.visitVarInsn(type.equals("I") ? ILOAD : ALOAD, index);
    m.visitFieldInsn(PUTFIELD, owner, name, type);
  }

  static void vanilla(String jar) throws Exception {
    var area = read(jar, AREA);
    var w = start(AREA);
    var ctor = method(w, "<init>", "(L" + LEVEL + ";I)V");
    field(w, ctor, AREA, "level", "L" + LEVEL + ";", 1);
    field(w, ctor, AREA, "viewDistance", "I", 2);
    end(ctor, RETURN);
    find(area, "getViewDistance").accept(w);
    var at = method(w, "getRenderSectionAt", find(area, "getRenderSectionAt").desc);
    at.visitTypeInsn(NEW, SECTION);
    at.visitInsn(DUP);
    at.visitVarInsn(ALOAD, 1);
    at.visitMethodInsn(INVOKESPECIAL, SECTION, "<init>", "(Lnet/minecraft/core/BlockPos;)V", false);
    end(at, ARETURN);
    save(w, AREA);
    var section = read(jar, SECTION);
    w = start(SECTION);
    ctor = method(w, "<init>", "(Lnet/minecraft/core/BlockPos;)V");
    field(w, ctor, SECTION, "pos", "Lnet/minecraft/core/BlockPos;", 1);
    end(ctor, RETURN);
    var rel = method(w, "getRelativeOrigin", find(section, "getRelativeOrigin").desc);
    rel.visitVarInsn(ALOAD, 0);
    rel.visitFieldInsn(GETFIELD, SECTION, "pos", "Lnet/minecraft/core/BlockPos;");
    end(rel, ARETURN);
    save(w, SECTION);
    var graph = read(jar, GRAPH);
    w = start(GRAPH);
    ctor = method(w, "<init>", "(L" + AREA + ";)V");
    field(w, ctor, GRAPH, "viewArea", "L" + AREA + ";", 1);
    end(ctor, RETURN);
    find(graph, "isInViewDistance").accept(w);
    find(graph, "getRelativeFrom").accept(w);
    save(w, GRAPH);
  }

  static void sodium(String jar) throws Exception {
    var manager = read(jar, MANAGER);
    var w = start(MANAGER);
    String desc = find(manager, "<init>").desc;
    var ctor = method(w, "<init>", desc.replace(CLIENT, LEVEL));
    field(w, ctor, MANAGER, "level", "L" + LEVEL + ";", 1);
    end(ctor, RETURN);
    for (var arg : Type.getArgumentTypes(desc)) {
      if (arg.getSort() == Type.OBJECT && !arg.getInternalName().equals(CLIENT))
        save(start(arg.getInternalName()), arg.getInternalName());
    }
    for (String name : new String[] {"onChunkAdded", "onChunkRemoved"}) {
      var loop = find(manager, name);
      for (var insn : loop.instructions) {
        if (insn instanceof FieldInsnNode f) f.desc = f.desc.replace(CLIENT, LEVEL);
        if (insn instanceof MethodInsnNode m && m.owner.equals(CLIENT)) m.owner = LEVEL;
      }
      loop.accept(w);
    }
    for (String name : new String[] {"onSectionAdded", "onSectionRemoved"}) {
      var sig = find(manager, name).desc;
      var m = method(w, name, sig);
      for (int i = 1; i <= 3; i++) m.visitVarInsn(ILOAD, i);
      m.visitMethodInsn(INVOKESTATIC, "testmod/VerticalProbe", name, sig, false);
      end(m, RETURN);
    }
    end(method(w, "prepareFrame", find(manager, "prepareFrame").desc), RETURN);
    save(w, MANAGER);
  }

  public static void main(String[] args) throws Exception {
    output = Path.of(args[0]);
    vanilla(args[1]);
    if (args.length > 2) sodium(args[2]);
  }
}
