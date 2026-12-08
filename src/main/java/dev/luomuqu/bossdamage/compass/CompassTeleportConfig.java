package dev.luomuqu.bossdamage.compass;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.luomuqu.bossdamage.BossDamageCompat;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Server-controlled independently of boss damage and client HUD settings. */
public final class CompassTeleportConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile boolean enabled = true;
    private static final class Settings { boolean allowTeleportWithoutCheats = true; }

    private CompassTeleportConfig() {}
    public static boolean enabled() { return enabled; }

    public static void load(Path file) {
        try {
            Settings settings;
            if (Files.exists(file)) {
                settings = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Settings.class);
                if (settings == null) throw new IllegalArgumentException("Empty compass teleport configuration");
            } else {
                settings = new Settings();
                Files.createDirectories(file.toAbsolutePath().getParent());
                Files.writeString(file, GSON.toJson(settings) + System.lineSeparator(), StandardCharsets.UTF_8);
            }
            enabled = settings.allowTeleportWithoutCheats;
        } catch (IOException | RuntimeException ex) {
            enabled = false;
            BossDamageCompat.LOGGER.error("Cannot read {}. Compass teleport permission extension disabled; original file retained.", file, ex);
        }
    }
}
