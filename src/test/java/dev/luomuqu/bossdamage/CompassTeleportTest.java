package dev.luomuqu.bossdamage;

import dev.luomuqu.bossdamage.compass.CompassTeleportConfig;
import dev.luomuqu.bossdamage.transform.CompassTeleportPatcher;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;
import java.nio.file.*;
import java.lang.reflect.Method;
import java.util.*;
import java.util.zip.ZipFile;

/** Execute the real compass permission methods against minimal server/player type fixtures. */
public final class CompassTeleportTest {
    private static final String SERVER = "net/minecraft/server/MinecraftServer";
    private static final String PLAYER = "net/minecraft/world/entity/player/Player";
    private static final String SERVER_PLAYER = "net/minecraft/server/level/ServerPlayer";

    public static void main(String[] args) throws Exception {
        Path mods = Path.of(args[0]);
        Path dir = Files.createTempDirectory(Path.of(args[1]), "compass-test-");
        Path config = dir.resolve("compass.json");
        try {
            for (String mod : List.of("explorerscompass", "naturescompass")) {
                Path jar;
                try (var files = Files.list(mods)) {
                    jar = files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).startsWith(mod)
                            && p.toString().endsWith(".jar")).findFirst().orElseThrow();
                }
                verifyJar(jar, mod, config);
            }
        } finally { Files.deleteIfExists(config); Files.deleteIfExists(dir); }
        System.out.println("PASS: both real compass permission methods allow non-OP survival players without cheats; "
                + "disabled mode retains original cheats/OP/permission rules; client/null checks and existing teleport/item/FOUND gates retained.");
    }

    private static void verifyJar(Path jar, String mod, Path config) throws Exception {
        String prefix = "com/chaosthedude/" + mod + "/";
        ClassNode node;
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            node = read(zip, prefix + "util/PlayerUtils.class");
            Map<String, byte[]> originals = new HashMap<>();
            for (MethodNode method : node.methods) if (!method.name.equals("canTeleport")) originals.put(method.name + method.desc, methodBytes(method));
            check(CompassTeleportPatcher.supports(node), "supported permission method " + mod);
            check(CompassTeleportPatcher.patch(node) == 1, "one permission method patched " + mod);
            check(CompassTeleportPatcher.patch(node) == 0, "idempotence " + mod);
            for (MethodNode method : node.methods) {
                if (method.name.equals("canTeleport")) new Analyzer<>(new BasicVerifier()).analyze(node.name, method);
                else check(Arrays.equals(originals.get(method.name + method.desc), methodBytes(method)), "unrelated permission method unchanged " + method.name);
            }
            String item = mod.equals("explorerscompass") ? "ExplorersCompassItem" : "NaturesCompassItem";
            ClassNode itemNode = read(zip, prefix + "items/" + item + ".class");
            ClassNode packet = read(zip, prefix + "network/TeleportPacket.class");
            check(callsPermission(itemNode, node.name), "server UI sync uses patched permission");
            check(callsPermission(packet, node.name), "teleport handler uses patched permission");
            check(hasField(itemNode, "allowTeleport") && hasField(packet, "allowTeleport"), "original master switch gates both paths");
            check(hasField(packet, "FOUND"), "found target still required");
            check(hasCall(packet, "getFoundStructureX") || hasCall(packet, "getFoundBiomeX"), "target coordinates still read from compass");
        }
        executePermission(node, config);
    }

    private static void executePermission(ClassNode patched, Path config) throws Exception {
        // Keep the real canTeleport algorithm and injected hook. Its environment queries are
        // replaced with controllable booleans; no world or real player profile is constructed.
        Map<String, String> queries = Map.of("cheatModeEnabled", "fixtureCheats", "isOp", "fixtureOp", "hasPermission", "fixturePermission");
        patched.methods.removeIf(m -> !m.name.equals("canTeleport") && !queries.containsKey(m.name));
        for (MethodNode method : patched.methods) {
            if (!queries.containsKey(method.name)) continue;
            String field = queries.get(method.name);
            patched.fields.add(new FieldNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, field, "Z", null, null));
            method.instructions.clear();
            method.tryCatchBlocks.clear();
            if (method.localVariables != null) method.localVariables.clear();
            method.visibleLocalVariableAnnotations = null;
            method.invisibleLocalVariableAnnotations = null;
            method.instructions.add(new FieldInsnNode(Opcodes.GETSTATIC, patched.name, field, "Z"));
            method.instructions.add(new InsnNode(Opcodes.IRETURN));
            method.maxStack = 1;
        }
        Map<String, byte[]> definitions = new HashMap<>();
        definitions.put(SERVER, emptyType(SERVER, "java/lang/Object"));
        definitions.put(PLAYER, emptyType(PLAYER, "java/lang/Object"));
        definitions.put(SERVER_PLAYER, emptyType(SERVER_PLAYER, PLAYER));
        definitions.put(patched.name, classBytes(patched));
        try (var in = CompassTeleportTest.class.getClassLoader().getResourceAsStream(CompassTeleportPatcher.HOOK + ".class")) {
            if (in == null) throw new AssertionError("Missing production hook");
            definitions.put(CompassTeleportPatcher.HOOK, in.readAllBytes());
        }
        ClassLoader loader = new ClassLoader(CompassTeleportTest.class.getClassLoader()) {
            @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (!definitions.containsKey(name.replace('.', '/'))) return super.loadClass(name, resolve);
                synchronized (getClassLoadingLock(name)) {
                    Class<?> loaded = findLoadedClass(name);
                    if (loaded == null) {
                        byte[] bytes = definitions.get(name.replace('.', '/'));
                        loaded = defineClass(name, bytes, 0, bytes.length);
                    }
                    if (resolve) resolveClass(loaded);
                    return loaded;
                }
            }
        };
        Class<?> serverType = loader.loadClass(SERVER.replace('/', '.'));
        Class<?> playerType = loader.loadClass(PLAYER.replace('/', '.'));
        Object server = serverType.getConstructor().newInstance();
        Object serverPlayer = loader.loadClass(SERVER_PLAYER.replace('/', '.')).getConstructor().newInstance();
        Object clientPlayer = playerType.getConstructor().newInstance();
        Class<?> utility = loader.loadClass(patched.name.replace('/', '.'));
        Method method = utility.getMethod("canTeleport", serverType, playerType);

        Files.deleteIfExists(config);
        CompassTeleportConfig.load(config);
        check(CompassTeleportConfig.enabled(), "new install enables feature");
        check((boolean) method.invoke(null, server, serverPlayer), "non-OP + cheats off gets compass permission");
        check(!(boolean) method.invoke(null, null, serverPlayer), "no server is not granted");
        check(!(boolean) method.invoke(null, server, clientPlayer), "local client cannot grant itself server permission");
        check(!(boolean) method.invoke(null, server, null), "null player is not granted");

        Files.writeString(config, "{\"allowTeleportWithoutCheats\":false}");
        CompassTeleportConfig.load(config);
        check(!(boolean) method.invoke(null, server, serverPlayer), "switch off restores restriction");
        utility.getField("fixtureOp").setBoolean(null, true);
        check((boolean) method.invoke(null, server, serverPlayer), "original OP permission preserved when switch off");
        utility.getField("fixtureOp").setBoolean(null, false);
        utility.getField("fixtureCheats").setBoolean(null, true);
        check((boolean) method.invoke(null, server, serverPlayer), "original cheats permission preserved");
        utility.getField("fixtureCheats").setBoolean(null, false);
        if (patched.fields.stream().anyMatch(f -> f.name.equals("fixturePermission"))) {
            utility.getField("fixturePermission").setBoolean(null, true);
            check((boolean) method.invoke(null, server, serverPlayer), "Nature's Compass permission-node grant preserved");
        }
    }

    private static ClassNode read(ZipFile zip, String path) throws Exception {
        ClassNode node = new ClassNode();
        try (var in = zip.getInputStream(zip.getEntry(path))) { new ClassReader(in).accept(node, 0); }
        return node;
    }
    private static boolean callsPermission(ClassNode node, String owner) {
        for (MethodNode method : node.methods) for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof MethodInsnNode call && call.owner.equals(owner) && call.name.equals("canTeleport")
                    && call.desc.equals(CompassTeleportPatcher.DESCRIPTOR)) return true;
        }
        return false;
    }
    private static boolean hasCall(ClassNode node, String name) {
        for (MethodNode method : node.methods) for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof MethodInsnNode call && call.name.equals(name)) return true;
        }
        return false;
    }
    private static boolean hasField(ClassNode node, String name) {
        for (MethodNode method : node.methods) for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof FieldInsnNode field && field.name.equals(name)) return true;
        }
        return false;
    }
    private static byte[] methodBytes(MethodNode method) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, "test/MethodSnapshot", null, "java/lang/Object", null);
        method.accept(writer);
        writer.visitEnd();
        return writer.toByteArray();
    }
    private static byte[] classBytes(ClassNode node) {
        ClassWriter writer = new ClassWriter(0); node.accept(writer); return writer.toByteArray();
    }
    private static byte[] emptyType(String name, String parent) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, name, null, parent, null);
        MethodVisitor constructor = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        constructor.visitCode();
        constructor.visitVarInsn(Opcodes.ALOAD, 0);
        constructor.visitMethodInsn(Opcodes.INVOKESPECIAL, parent, "<init>", "()V", false);
        constructor.visitInsn(Opcodes.RETURN);
        constructor.visitMaxs(1, 1);
        constructor.visitEnd(); writer.visitEnd(); return writer.toByteArray();
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
