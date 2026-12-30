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
    m.visitVarInsn(type.equals("I") ? ILOAD : type.equals("F") ? FLOAD : ALOAD, index);
    m.visitFieldInsn(PUTFIELD, owner, name, type);
  }

  static void vanilla(String jar) throws Exception {
    String projection = "net/minecraft/client/renderer/GameRenderer";
    var renderer = start(projection);
    var init = method(renderer, "<init>", "(F)V");
    field(renderer, init, projection, "renderDistance", "F", 1);
    end(init, RETURN);
    find(read(jar, projection), "getDepthFar").accept(renderer);
    save(renderer, projection);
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

  // Keep real fog and light math. Stand in for the GPU and audio engine, and check
  // the hooked call sites exist in the local client before building the test methods.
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

    // Capture the final pixel on the CPU. Copy the actual call below so a missing or
    // changed client hook fails the test even though the production mixin is optional.
    String image = "com/mojang/blaze3d/platform/NativeImage";
    w = start(image);
    end(method(w, "<init>", "()V"), RETURN);
    var write = method(w, "setPixelRGBA", "(III)V");
    for (int i = 1; i <= 3; i++) write.visitVarInsn(ILOAD, i);
    write.visitMethodInsn(INVOKESTATIC, "testmod/VerticalProbe", "onPixel", "(III)V", false);
    end(write, RETURN);
    save(w, image);

    w = start(light);
    source = read(jar, light);
    find(source, "getBrightness").accept(w);
    var update = find(source, "updateLightTexture");
    var m = method(w, update.name, "(" + type + "III)F");
    // Copy both brightness lookups in client order. First sky, then emitted block light.
    for (int i = 0; i < 2; i++) {
      m.visitVarInsn(ALOAD, 1);
      m.visitVarInsn(ILOAD, i == 0 ? 3 : 2);
      call(update, "getBrightness", m, i);
      m.visitVarInsn(FSTORE, 5 + i);
    }
    m.visitVarInsn(FLOAD, 5);
    m.visitVarInsn(FLOAD, 6);
    m.visitMethodInsn(INVOKESTATIC, "testmod/VerticalProbe", "onLight", "(FF)V", false);
    m.visitTypeInsn(NEW, image);
    m.visitInsn(DUP);
    m.visitMethodInsn(INVOKESPECIAL, image, "<init>", "()V", false);
    for (int i = 2; i <= 4; i++) m.visitVarInsn(ILOAD, i);
    var pixel = call(update, "setPixelRGBA", m, 0);
    if (pixel.getOpcode() != INVOKEVIRTUAL
        || !pixel.owner.equals(image)
        || !pixel.desc.equals("(III)V"))
      throw new AssertionError("Unexpected LightTexture pixel write");
    m.visitVarInsn(FLOAD, 5);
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

  static MethodInsnNode call(MethodNode source, String name, MethodVisitor out, int ordinal) {
    for (var insn : source.instructions)
      if (insn instanceof MethodInsnNode m && m.name.equals(name) && ordinal-- == 0) {
        m.accept(out);
        return m;
      }
    throw new AssertionError("Missing call " + name + " in " + source.name);
  }

  static void sodium(String jar) throws Exception {
    // Keep Sodium's signed section distances and real camera rounding in this isolated test.
    String prefix = "net/caffeinemc/mods/sodium/client/render/";
    String camera = prefix + "viewport/CameraTransform", section = prefix + "chunk/RenderSection";
    String culler = prefix + "chunk/occlusion/OcclusionCuller";
    var cam = new ClassWriter(0);
    read(jar, camera).accept(cam);
    save(cam, camera);
    var sec = start(section);
    var init = method(sec, "<init>", "(III)V");
    var source = read(jar, section);
    for (int i = 0; i < 3; i++) {
      var axis = "XYZ".substring(i, i + 1);
      field(sec, init, section, "chunk" + axis, "I", i + 1);
      find(source, "getOrigin" + axis).accept(sec);
    }
    end(init, RETURN);
    save(sec, section);
    var distance = start(culler);
    var original = read(jar, culler);
    find(original, "nearestToZero").accept(distance);
    find(original, "isWithinRenderDistance").accept(distance);
    save(distance, culler);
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
    environment(args[1]);
    if (args.length > 2) sodium(args[2]);
  }
}
