package dev.luomuqu.bossdamage.transform;

import cpw.mods.modlauncher.serviceapi.ILaunchPluginService;
import org.spongepowered.asm.launch.MixinLaunchPluginLegacy;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipFile;

/** Exercises the real Mixin 0.8.5 provider that rejected the previous startup call. */
public final class MixinPluginCompatibilityTest {
    public static void main(String[] args) throws Exception {
        Map<String, byte[]> bytecode = new HashMap<>();
        String entity = "net.minecraft.world.entity.LivingEntity";
        readClass(bytecode, Path.of(args[0]), entity);
        String nature = "com.chaosthedude.naturescompass.util.PlayerUtils";
        String explorer = "com.chaosthedude.explorerscompass.util.PlayerUtils";
        try (var files = Files.list(Path.of(args[1]))) {
            for (Path path : files.filter(p -> p.toString().endsWith(".jar")).toList()) {
                String filename = path.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                if (filename.startsWith("naturescompass-")) readClass(bytecode, path, nature);
                if (filename.startsWith("explorerscompass-")) readClass(bytecode, path, explorer);
            }
        }
        check(bytecode.containsKey(nature) && bytecode.containsKey(explorer), "real compass fixtures present");
        try (var in = String.class.getResourceAsStream("String.class")) {
            bytecode.put("java.lang.String", in.readAllBytes());
        }

        // Only substitute the loader's byte source. Parsing and boolean-argument handling
        // are the actual production MixinLaunchPluginLegacy methods from the installed JAR.
        MixinLaunchPluginLegacy provider = new MixinLaunchPluginLegacy();
        ILaunchPluginService.ITransformerLoader loader = name -> {
            byte[] bytes = bytecode.get(name);
            if (bytes == null) throw new ClassNotFoundException(name);
            return bytes;
        };
        Field field = MixinLaunchPluginLegacy.class.getDeclaredField("transformerLoader");
        field.setAccessible(true);
        field.set(provider, loader);

        try {
            provider.getClassNode(entity, false);
            throw new AssertionError("Expected the original ModLauncher startup failure");
        } catch (IllegalArgumentException original) {
            check(original.getMessage().contains("untransformed bytecode"), "original crash reproduced");
        }

        String damageMixin = "dev.luomuqu.bossdamage.mixin.EntityDamageMixin";
        String compassMixin = "dev.luomuqu.bossdamage.mixin.CompassTeleportMixin";
        check(DamageMixinPlugin.supportsTarget(provider, entity, damageMixin), "real entity accepted");
        check(DamageMixinPlugin.supportsTarget(provider, nature, compassMixin), "Nature's Compass accepted");
        check(DamageMixinPlugin.supportsTarget(provider, explorer, compassMixin), "Explorer's Compass accepted");
        check(!DamageMixinPlugin.supportsTarget(provider, "java.lang.String", damageMixin), "unrelated class skipped");
        check(!DamageMixinPlugin.supportsTarget(provider, entity, compassMixin), "unsupported compass method skipped");
        check(!DamageMixinPlugin.supportsTarget(provider, "adventurehelper.missing.OptionalTarget", compassMixin), "absent optional target skipped");
        System.out.println("PASS: actual Mixin/ModLauncher provider reproduces old startup exception; corrected target selection accepts real entity/compass classes and skips absent/unsupported targets.");
    }

    private static void readClass(Map<String, byte[]> bytes, Path jar, String name) throws Exception {
        try (ZipFile zip = new ZipFile(jar.toFile()); var in = zip.getInputStream(zip.getEntry(name.replace('.', '/') + ".class"))) {
            bytes.put(name, in.readAllBytes());
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
