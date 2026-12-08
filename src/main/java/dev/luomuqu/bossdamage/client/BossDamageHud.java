package dev.luomuqu.bossdamage.client;

import dev.luomuqu.bossdamage.EntityRules;
import dev.luomuqu.bossdamage.network.ConversionNotice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.*;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class BossDamageHud {
    private static final String KEY = "luomuqu_boss_damage.hud.";
    private static final HudState STATE = new HudState();
    private static Object world;
    private static LivingEntity lookedAt;
    private static List<Line> monsterLines = List.of();
    private static List<Line> noticeLines = List.of();
    private static int ticks;
    private record Line(String text, int color) {}

    public static void receive(ConversionNotice notice) {
        Minecraft minecraft = Minecraft.m_91087_();
        if (minecraft.f_91073_ == null || !dimension(minecraft).equals(notice.dimension())) return;
        synchronizeWorld(minecraft);
        STATE.accept(notice, now());
        noticeLines = List.of(new Line(tr("converted"), 0x78DBBD), new Line(notice.displayName(), 0xFFFFFF),
                new Line(tr("conversion", damageLabel(notice.originalType())), 0xC0CEE0));
        ticks = 0;
    }

    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }
    public static void settingsChanged() { ticks = 0; }

    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.m_91087_();
        if (minecraft.f_91073_ == null || minecraft.f_91074_ == null) { clear(); return; }
        synchronizeWorld(minecraft);
        HudSettings settings = HudSettings.current();
        if (!settings.showMonsterInfo) { monsterLines = List.of(); lookedAt = null; return; }
        if (minecraft.f_91080_ != null || minecraft.f_91066_.f_92062_) return;
        if (ticks++ % 4 != 0) return; // Ray cast and format text at 5 Hz, never on each rendered frame.
        lookedAt = aimedMonster(minecraft);
        ConversionNotice recent = STATE.recent(now(), settings.notificationSeconds * 1000L, dimension(minecraft));
        LivingEntity target = lookedAt;
        if (target == null && recent != null) {
            Entity candidate = minecraft.f_91073_.m_6815_(recent.entityId());
            // Numeric entity IDs can be reused. A stale notification must never point at another mob.
            if (candidate != null && candidate.m_20148_().equals(recent.uuid())) target = living(candidate);
        }
        if (target == null) {
            monsterLines = recent == null ? List.of() : List.of(new Line(tr("monster"), 0x9EBDFF),
                    new Line(recent.displayName(), 0xFFFFFF), new Line(recent.entityType(), 0x97A5BB),
                    new Line(tr("unavailable"), 0x97A5BB));
            return;
        }
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(target.m_6095_());
        String id = key == null ? "?" : key.toString();
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(tr(lookedAt != null ? "aimed" : "recent"), 0x9EBDFF));
        lines.add(new Line(target.m_5446_().getString(), 0xFFFFFF));
        lines.add(new Line(id, 0x97A5BB));
        lines.add(new Line(tr("health", number(target.m_21223_()), number(target.m_21233_())), 0xA0E4B3));
        lines.add(new Line(tr("stats", target.m_21230_(), number(minecraft.f_91074_.m_20270_(target))), 0xC0CEE0));
        if (EntityRules.isTrainingDummy(id)) lines.add(new Line(tr("dummy"), 0xE5C18D));
        monsterLines = List.copyOf(lines);
    }

    public static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft minecraft = Minecraft.m_91087_();
        HudSettings settings = HudSettings.current();
        if (minecraft.f_91073_ == null || minecraft.f_91074_ == null || minecraft.f_91080_ != null
                || minecraft.f_91066_.f_92062_ || (!settings.showMonsterInfo && !settings.showConversionNotifications)) return;
        ConversionNotice recent = STATE.recent(now(), settings.notificationSeconds * 1000L, dimension(minecraft));
        List<Line> notice = settings.showConversionNotifications && recent != null ? noticeLines : List.of();
        List<Line> monster = settings.showMonsterInfo ? monsterLines : List.of();
        if (notice.isEmpty() && monster.isEmpty()) return;
        int width = Math.min(250, screenWidth - 16);
        int totalHeight = height(notice) + height(monster) + (!notice.isEmpty() && !monster.isEmpty() ? 6 : 0);
        if (width < 80 || totalHeight > screenHeight - 8) return;
        int x = Math.max(4, screenWidth - Math.min(settings.rightOffset, screenWidth - width - 4) - width);
        int y = Math.min(settings.topOffset, Math.max(4, screenHeight - totalHeight - 4));
        if (!notice.isEmpty()) {
            panel(graphics, minecraft.f_91062_, notice, x, y, width, 0x78DBBD);
            y += height(notice) + 6;
        }
        if (!monster.isEmpty()) panel(graphics, minecraft.f_91062_, monster, x, y, width, 0x9EBDFF);
    }

    private static void panel(GuiGraphics graphics, Font font, List<Line> lines, int x, int y, int width, int accent) {
        graphics.m_280509_(x, y, x + width, y + height(lines), 0xCE131A25);
        graphics.m_280509_(x, y, x + 2, y + height(lines), 0xFF000000 | accent);
        int textY = y + 7;
        for (Line line : lines) {
            String text = line.text();
            if (font.m_92895_(text) > width - 18) text = font.m_92834_(text, width - 18 - font.m_92895_("…")) + "…";
            graphics.m_280056_(font, text, x + 8, textY, line.color(), true);
            textY += 12;
        }
    }

    private static LivingEntity aimedMonster(Minecraft minecraft) {
        Entity camera = minecraft.m_91288_();
        if (camera == null) return null;
        Vec3 start = camera.m_20299_(1.0F);
        Vec3 ray = camera.m_20252_(1.0F).m_82490_(64.0);
        Vec3 end = start.m_82549_(ray);
        HitResult block = camera.m_19907_(64.0, 1.0F, false);
        double limit = start.m_82557_(block.m_82450_());
        EntityHitResult hit = ProjectileUtil.m_37287_(camera, start, end, camera.m_20191_().m_82369_(ray).m_82400_(1.0),
                entity -> !entity.m_5833_() && entity.m_6087_() && living(entity) != null
                        && !(living(entity) instanceof Player), limit);
        return hit == null ? null : living(hit.m_82443_());
    }

    private static LivingEntity living(Entity entity) {
        if (entity instanceof LivingEntity living) return living;
        if (entity instanceof PartEntity<?> part && part.getParent() instanceof LivingEntity living) return living;
        return null;
    }
    private static int height(List<Line> lines) { return lines.isEmpty() ? 0 : 12 * lines.size() + 12; }
    private static long now() { return System.nanoTime() / 1_000_000L; }
    private static String dimension(Minecraft minecraft) { return minecraft.f_91073_.m_46472_().m_135782_().toString(); }
    private static String tr(String key, Object... args) { return Component.m_237110_(KEY + key, args).getString(); }
    private static String number(float value) { return String.format(Locale.ROOT, "%.1f", value); }
    private static String damageLabel(String id) {
        if (id.startsWith("tacz:") || id.startsWith("superbwarfare:")) return tr("gun");
        if (id.startsWith("irons_spellbooks:") || id.startsWith("goety:") || id.contains("magic") || id.contains("spell")) return tr("spell");
        if (id.contains("arrow") || id.contains("trident") || id.contains("projectile")) return tr("ranged");
        return id;
    }
    private static void synchronizeWorld(Minecraft minecraft) {
        if (world != minecraft.f_91073_) { clear(); world = minecraft.f_91073_; }
    }
    private static void clear() {
        STATE.clear(); world = null; lookedAt = null; ticks = 0;
        monsterLines = List.of(); noticeLines = List.of();
    }
}
