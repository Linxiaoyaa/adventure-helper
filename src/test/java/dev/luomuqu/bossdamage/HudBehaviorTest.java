package dev.luomuqu.bossdamage;

import dev.luomuqu.bossdamage.client.HudSettings;
import dev.luomuqu.bossdamage.client.HudState;
import dev.luomuqu.bossdamage.network.ConversionNotice;
import dev.luomuqu.bossdamage.network.DamageNetwork;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

public final class HudBehaviorTest {
    public static void main(String[] args) throws Exception {
        ConversionNotice notice = new ConversionNotice(42, UUID.randomUUID(), "minecraft:overworld",
                "cataclysm:ender_guardian", "末影守卫", "irons_spellbooks:fireball");
        HudState state = new HudState();
        state.accept(notice, 1000);
        check(state.recent(5999, 5000, notice.dimension()) == notice, "visible during configured lifetime");
        check(state.recent(6000, 5000, notice.dimension()) == null, "expires at boundary");
        check(state.recent(2000, 5000, "minecraft:the_nether") == null, "different dimension hidden");
        check(state.recent(999, 5000, notice.dimension()) == null, "clock discontinuity hidden");
        state.clear();
        check(state.recent(2000, 5000, notice.dimension()) == null, "disconnect/rejoin to same dimension cannot show stale notice");
        verifySettings(Path.of(args[0]));
        verifyCodec(notice);
        System.out.println("PASS: HUD independent toggles + persistence, TTL boundary, world/disconnect cleanup, bounded Unicode packet round-trip.");
    }

    private static void verifySettings(Path build) throws Exception {
        Path dir = Files.createTempDirectory(build, "hud-settings-test-");
        Path file = dir.resolve("client.json");
        try {
            HudSettings.load(file);
            check(HudSettings.current().showConversionNotifications && HudSettings.current().showMonsterInfo, "new install defaults");
            HudSettings.current().showConversionNotifications = false;
            HudSettings.current().showMonsterInfo = true;
            check(HudSettings.save(), "save notice toggle independently");
            HudSettings.load(file);
            check(!HudSettings.current().showConversionNotifications && HudSettings.current().showMonsterInfo, "notice toggle persisted independently");
            HudSettings.current().showConversionNotifications = true;
            HudSettings.current().showMonsterInfo = false;
            check(HudSettings.save(), "save monster toggle independently");
            HudSettings.load(file);
            check(HudSettings.current().showConversionNotifications && !HudSettings.current().showMonsterInfo, "monster toggle persisted independently");
            Files.writeString(file, "{\"notificationSeconds\":999,\"topOffset\":-1,\"rightOffset\":99999}", StandardCharsets.UTF_8);
            HudSettings.load(file);
            check(HudSettings.current().notificationSeconds == 30 && HudSettings.current().topOffset == 0
                    && HudSettings.current().rightOffset == 1000, "layout and lifetime bounds");
        } finally { Files.deleteIfExists(file); Files.deleteIfExists(dir); }
    }

    private static void verifyCodec(ConversionNotice notice) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            DamageNetwork.encode(notice, buffer);
            check(notice.equals(DamageNetwork.decode(buffer)), "target UUID and Unicode name round-trip");
            check(buffer.readableBytes() == 0, "codec consumed full packet");
            ConversionNotice longName = new ConversionNotice(42, notice.uuid(), notice.dimension(), notice.entityType(), "守".repeat(300), notice.originalType());
            buffer.clear();
            DamageNetwork.encode(longName, buffer);
            check(DamageNetwork.decode(buffer).displayName().length() == 256, "network string bound");
        } finally { buffer.release(); }
    }

    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
