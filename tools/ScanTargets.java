import dev.luomuqu.bossdamage.transform.DamagePatcher;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;

/** Index bytecode, never load mod/entity classes into the build JVM. */
public final class ScanTargets {
    public static void main(String[] args) throws Exception {
        Path minecraftJar = Path.of(args[0]), mods = Path.of(args[1]), output = Path.of(args[2]);
        Map<String, String> parents = new HashMap<>();
        Map<String, String> candidates = new TreeMap<>();
        List<Path> jars = new ArrayList<>(List.of(minecraftJar));
        try (var files = Files.list(mods)) {
            files.filter(f -> f.toString().endsWith(".jar")).sorted().forEach(jars::add);
        }
        for (Path jar : jars) {
            try (ZipFile zip = new ZipFile(jar.toFile())) {
                var entries = zip.entries();
                while (entries.hasMoreElements()) {
                    var entry = entries.nextElement();
                    if (!entry.getName().endsWith(".class") || entry.getName().startsWith("META-INF/")) continue;
                    ClassNode node = new ClassNode();
                    try (var in = zip.getInputStream(entry)) {
                        new ClassReader(in).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    }
                    parents.putIfAbsent(node.name, node.superName == null ? "" : node.superName);
                    if (node.methods.stream().anyMatch(m -> DamagePatcher.sourceSlot(m) >= 0)) {
                        candidates.putIfAbsent(node.name, jar.getFileName().toString());
                    }
                }
            }
        }
        // Forge adds multipart entities that are not in the vanilla SRG jar.
        parents.put("net/minecraftforge/entity/PartEntity", "net/minecraft/world/entity/Entity");
        List<String> targets = new ArrayList<>();
        StringBuilder catalog = new StringBuilder("class\tjar\n");
        for (var entry : candidates.entrySet()) {
            if (isEntity(entry.getKey(), parents)) {
                targets.add(entry.getKey().replace('/', '.'));
                catalog.append(entry.getKey().replace('/', '.')).append('\t').append(entry.getValue()).append('\n');
            }
        }
        if (!targets.contains("net.minecraft.world.entity.LivingEntity") || targets.size() < 10) {
            throw new IllegalStateException("Invalid/incomplete target scan: " + targets.size());
        }
        Files.createDirectories(output);
        StringBuilder java = new StringBuilder("package dev.luomuqu.bossdamage.mixin;\n\n")
                .append("import org.spongepowered.asm.mixin.Mixin;\nimport org.spongepowered.asm.mixin.Pseudo;\n\n")
                .append("/** Generated from declared damage methods; runtime boss/dummy filtering is in DamageHooks. */\n")
                .append("@Pseudo\n@Mixin(targets = {\n");
        for (int i = 0; i < targets.size(); i++) {
            java.append("    \"").append(targets.get(i)).append(i + 1 == targets.size() ? "\"\n" : "\",\n");
        }
        java.append("}, remap = false, priority = 1)\npublic abstract class EntityDamageMixin {}\n");
        Files.writeString(output.resolve("EntityDamageMixin.java"), java, StandardCharsets.UTF_8);
        Files.writeString(output.resolve("damage-targets.tsv"), catalog, StandardCharsets.UTF_8);
        System.out.println("Indexed " + parents.size() + " classes from " + jars.size() + " JARs; " + targets.size() + " entity damage targets.");
    }

    private static boolean isEntity(String name, Map<String, String> parents) {
        Set<String> seen = new HashSet<>();
        for (String current = name; current != null && seen.add(current); current = parents.get(current)) {
            if (current.equals("net/minecraft/world/entity/Entity")) return true;
        }
        return false;
    }
}
