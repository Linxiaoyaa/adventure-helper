package dev.luomuqu.bossdamage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class DamageConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:(?:[a-z0-9_./-]+|\\*)");
    private static volatile DamageConfig current = new DamageConfig();

    public boolean enabled = true;
    public boolean autoDetectBossBars = true;
    public boolean playerAttacksOnly = true;
    public boolean ignoreCataclysmRangeLimit = true;
    public boolean debugLogging = false;
    public List<String> includedEntities = new ArrayList<>(List.of(
            "minecraft:ender_dragon", "minecraft:wither",
            "cataclysm:ender_guardian", "cataclysm:netherite_monstrosity",
            "cataclysm:old_netherite_monstrosity", "cataclysm:ignis",
            "cataclysm:the_harbinger", "cataclysm:the_leviathan",
            "cataclysm:ancient_remnant", "cataclysm:ancient_ancient_remnant",
            "cataclysm:maledictus", "cataclysm:scylla",
            "mowziesmobs:ferrous_wroughtnaut", "mowziesmobs:frostmaw",
            "mowziesmobs:umvuthi", "mowziesmobs:barako", "mowziesmobs:sculptor",
            "goety:apostle", "goety:vizier", "goety:ender_keeper",
            "goety:hostile_redstone_monstrosity", "irons_spellbooks:dead_king"));
    public List<String> excludedEntities = new ArrayList<>(List.of("dummmmmmy:*", "minecraft:player"));

    public static DamageConfig current() { return current; }

    public static void load(Path file) {
        try {
            DamageConfig next;
            if (Files.exists(file)) {
                next = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), DamageConfig.class);
                if (next == null) throw new IllegalArgumentException("Empty configuration");
            } else {
                next = new DamageConfig();
                Files.createDirectories(file.toAbsolutePath().getParent());
                Files.writeString(file, GSON.toJson(next) + System.lineSeparator(), StandardCharsets.UTF_8);
            }
            validate(next.includedEntities);
            validate(next.excludedEntities);
            next.includedEntities = List.copyOf(next.includedEntities);
            next.excludedEntities = List.copyOf(next.excludedEntities);
            current = next;
        } catch (IOException | RuntimeException ex) {
            DamageConfig disabled = new DamageConfig();
            disabled.enabled = false;
            current = disabled;
            BossDamageCompat.LOGGER.error("Cannot read {}. Boss damage compatibility disabled; original file retained.", file, ex);
        }
    }

    private static void validate(List<String> patterns) {
        if (patterns == null) throw new IllegalArgumentException("Entity lists cannot be null");
        for (String pattern : patterns) {
            if (pattern == null || !ID.matcher(pattern).matches()) {
                throw new IllegalArgumentException("Invalid entity selector: " + pattern);
            }
        }
    }
}
