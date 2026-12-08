package dev.luomuqu.bossdamage.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.luomuqu.bossdamage.BossDamageCompat;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.io.IOException;

public final class HudSettings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static HudSettings current = new HudSettings();
    private static Path path;

    public boolean showConversionNotifications = true;
    public boolean showMonsterInfo = true;
    public int notificationSeconds = 5;
    public int rightOffset = 10;
    public int topOffset = 10;

    public static HudSettings current() { return current; }
    public static void load(Path file) {
        path = file;
        try {
            if (Files.exists(file)) {
                HudSettings loaded = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), HudSettings.class);
                if (loaded == null) throw new IllegalArgumentException("Empty HUD configuration");
                loaded.notificationSeconds = Math.max(1, Math.min(30, loaded.notificationSeconds));
                loaded.rightOffset = Math.max(0, Math.min(1000, loaded.rightOffset));
                loaded.topOffset = Math.max(0, Math.min(1000, loaded.topOffset));
                current = loaded;
            } else {
                save();
            }
        } catch (IOException | RuntimeException ex) {
            current = new HudSettings();
            BossDamageCompat.LOGGER.error("Cannot read HUD settings {}; using defaults without overwriting the file", file, ex);
        }
    }

    public static boolean save() {
        if (path == null) return false;
        Path temporary = null;
        try {
            Files.createDirectories(path.toAbsolutePath().getParent());
            temporary = Files.createTempFile(path.toAbsolutePath().getParent(), "boss-hud-", ".tmp");
            Files.writeString(temporary, GSON.toJson(current) + System.lineSeparator(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException ex) {
            BossDamageCompat.LOGGER.error("Cannot save HUD settings {}", path, ex);
            return false;
        } finally {
            if (temporary != null) try { Files.deleteIfExists(temporary); } catch (IOException ignored) {}
        }
    }
}
