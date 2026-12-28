import static org.objectweb.asm.Opcodes.*;

import java.nio.file.*;
import java.util.jar.JarFile;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Snapshot and environment fixtures only. */
public class RenderFixture {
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
    m.visitVarInsn(type.equals("I") ? ILOAD : type.equals("F") ? FLOAD : ALOAD, index);
    m.visitFieldInsn(PUTFIELD, owner, name, type);
  }

  static void environment(String jar) throws Exception {
    String prefix = "net/minecraft/client/", renderer = prefix + "renderer/";
    String camera = prefix + "Camera", fog = renderer + "DimensionSpecialEffects$OverworldEffects";
    String item = renderer + "item/ItemProperties", light = renderer + "LightTexture";
    String pos = "Lnet/minecraft/core/BlockPos;",
        type = "Lnet/minecraft/world/level/dimension/DimensionType;";
    // Check the local registration methods and retain their provider map shape.
    String entities = renderer + "entity/EntityRenderers";
    var model = read(jar, entities);
    var providers =
        model.fields.stream().filter(f -> f.name.equals("PROVIDERS")).findFirst().orElseThrow();
    var factory = start(entities);
    factory.visitField(providers.access, providers.name, providers.desc, null, null).visitEnd();
    var init = factory.visitMethod(ACC_STATIC, "<clinit>", "()V", null, null);
    init.visitCode();
    init.visitTypeInsn(NEW, "java/util/HashMap");
    init.visitInsn(DUP);
    init.visitMethodInsn(INVOKESPECIAL, "java/util/HashMap", "<init>", "()V", false);
    init.visitFieldInsn(PUTSTATIC, entities, providers.name, providers.desc);
    end(init, RETURN);
    for (String id : new String[] {"validateRegistrations", "createEntityRenderers"}) {
      boolean validate = id.startsWith("validate");
      var method = find(model, id);
      var v =
          factory.visitMethod(
              method.access, id, validate ? method.desc : "()Ljava/util/Map;", null, null);
      v.visitCode();
      if (validate) v.visitInsn(ICONST_1);
      else v.visitFieldInsn(GETSTATIC, entities, providers.name, providers.desc);
      end(v, validate ? IRETURN : ARETURN);
    }
    save(factory, entities);
    var w = start(camera);
    var ctor = method(w, "<init>", "(" + pos + ")V");
    field(w, ctor, camera, "pos", pos, 1);
    end(ctor, RETURN);
    var source = read(jar, camera);
    for (String name : new String[] {"setup", "reset"})
      end(method(w, name, find(source, name).desc), RETURN);
    var get = method(w, "getBlockPosition", find(source, "getBlockPosition").desc);
    get.visitVarInsn(ALOAD, 0);
    get.visitFieldInsn(GETFIELD, camera, "pos", pos);
    end(get, ARETURN);
    save(w, camera);

    w = start(fog);
    end(method(w, "<init>", "()V"), RETURN);
    source = read(jar, fog);
    find(source, "getBrightnessDependentFogColor").accept(w);
    find(source, "isFoggyAt").accept(w);
    save(w, fog);

    w = start(light);
    source = read(jar, light);
    find(source, "getBrightness").accept(w);
    var m = method(w, "updateLightTexture", "(" + type + ")F");
    m.visitVarInsn(ALOAD, 1);
    m.visitInsn(ICONST_0);
    call(find(source, "updateLightTexture"), "getBrightness", m, 0);
    end(m, FRETURN);
    end(method(w, "<init>", "()V"), RETURN);
    save(w, light);

    String mc = prefix + "Minecraft";
    w = start(mc);
    end(method(w, "<init>", "()V"), RETURN);
    var choose = find(read(jar, mc), "getSituationalMusic");
    m = method(w, "getSituationalMusic", "(L" + LEVEL + ";)Lnet/minecraft/resources/ResourceKey;");
    for (int i = 0; i < 2; i++) {
      m.visitVarInsn(ALOAD, 1);
      call(choose, "dimension", m, i);
      if (i == 0) m.visitInsn(POP);
    }
    end(m, ARETURN);
    save(w, mc);

    w = start(item);
    var compass = find(read(jar, item), "lambda$static$11");
    compass.desc = compass.desc.replace(CLIENT, LEVEL);
    compass.accept(w);
    save(w, item);

    w = start(item + "$1");
    end(method(w, "<init>", "()V"), RETURN);
    m = method(w, "unclampedCall", "(" + type + ")Z");
    m.visitVarInsn(ALOAD, 1);
    call(find(read(jar, item + "$1"), "unclampedCall"), "natural", m, 0);
    end(m, IRETURN);
    save(w, item + "$1");
  }

  static void call(MethodNode source, String name, MethodVisitor out, int ordinal) {
    for (var insn : source.instructions)
      if (insn instanceof MethodInsnNode m && m.name.equals(name) && ordinal-- == 0) {
        m.accept(out);
        return;
      }
    throw new AssertionError("Missing call " + name + " in " + source.name);
  }

  public static void main(String[] args) throws Exception {
    output = Path.of(args[0]);
    environment(args[1]);
  }
}
