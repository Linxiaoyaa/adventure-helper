package dev.luomuqu.bossdamage;

import dev.luomuqu.bossdamage.transform.DamagePatcher;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;

public final class DamageCompatibilityTest {
    public static void main(String[] args) throws Exception {
        verifyEntityPolicy();
        Path vanilla = Path.of(args[0]), mods = Path.of(args[1]);
        Map<Path, ZipFile> jars = new HashMap<>();
        int classes = 0, methods = 0, rangeHooks = 0;
        try {
            for (String line : Files.readAllLines(Path.of(args[2])).subList(1, Files.readAllLines(Path.of(args[2])).size())) {
                String[] columns = line.split("\t");
                Path path = columns[1].equals(vanilla.getFileName().toString()) ? vanilla : mods.resolve(columns[1]);
                ZipFile zip = jars.get(path);
                if (zip == null) { zip = new ZipFile(path.toFile()); jars.put(path, zip); }
                ClassNode node = new ClassNode();
                try (var in = zip.getInputStream(zip.getEntry(columns[0].replace('.', '/') + ".class"))) {
                    new ClassReader(in).accept(node, 0);
                }
                int expected = (int) node.methods.stream().filter(m -> DamagePatcher.sourceSlot(m) >= 0).count();
                check(DamagePatcher.patch(node) == expected, "entry coverage: " + node.name);
                check(DamagePatcher.patch(node) == 0, "idempotent patch: " + node.name);
                ClassWriter writer = new ClassWriter(0);
                node.accept(writer);
                ClassNode reread = new ClassNode();
                new ClassReader(writer.toByteArray()).accept(reread, 0);
                for (MethodNode method : reread.methods) {
                    if (DamagePatcher.sourceSlot(method) < 0) continue;
                    // BasicVerifier checks actual original method stacks and injected argument types
                    // without loading mod classes (which require Forge's transforming classloader).
                    new Analyzer<>(new BasicVerifier()).analyze(reread.name, method);
                    check(method.instructions.getFirst().getOpcode() == Opcodes.ALOAD, "hook precedes original code");
                    int reports = 0;
                    for (AbstractInsnNode insn : method.instructions) {
                        if (insn instanceof MethodInsnNode call && call.owner.equals(DamagePatcher.HOOK) && call.name.equals("rangeLimit")) rangeHooks++;
                        if (insn instanceof MethodInsnNode call && call.owner.equals(DamagePatcher.HOOK) && call.name.equals("reportAttack")) reports++;
                    }
                    check(reports == (DamagePatcher.isAttack(method) ? 1 : 0), "notifications only at actual attack entries: " + reread.name + "." + method.name);
                    methods++;
                }
                classes++;
            }
        } finally {
            for (ZipFile zip : jars.values()) zip.close();
        }
        check(classes > 10 && rangeHooks > 0, "real pack coverage and Cataclysm range hooks");
        System.out.println("PASS: dummy precedence, entity selection, disabled policy; real bytecode verified for "
                + classes + " entity classes / " + methods + " damage methods / " + rangeHooks + " range threshold reads.");
        System.out.println("Scope: offline policy + real-class bytecode verification; no gameplay claim.");
    }

    private static void verifyEntityPolicy() {
        List<String> includes = List.of("cataclysm:ignis", "dummmmmmy:*", "othermod:training_dummy");
        List<String> excludes = List.of("minecraft:player", "cataclysm:scylla");
        check(!EntityRules.eligible("dummmmmmy:target_dummy", true, includes, excludes, true), "dummy always excluded even if explicitly included and auto-detected");
        check(!EntityRules.eligible("othermod:training_dummy", true, includes, excludes, true), "other training dummy excluded");
        check(EntityRules.eligible("cataclysm:ignis", true, includes, excludes, false), "explicit boss");
        check(EntityRules.eligible("newmod:boss", true, includes, excludes, true), "auto boss");
        check(!EntityRules.eligible("minecraft:zombie", true, includes, excludes, false), "ordinary mob unchanged");
        check(!EntityRules.eligible("cataclysm:scylla", true, includes, excludes, true), "exclude wins over detection");
        check(!EntityRules.eligible("cataclysm:ignis", false, includes, excludes, true), "disabled unchanged");
        check(!EntityRules.matches(List.of("cataclysm:*"), "cataclysmfake:boss"), "namespace boundary");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
