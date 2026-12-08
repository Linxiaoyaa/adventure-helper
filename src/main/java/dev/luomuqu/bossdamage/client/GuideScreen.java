package dev.luomuqu.bossdamage.client;

import com.mojang.blaze3d.vertex.Tesselator;
import dev.luomuqu.bossdamage.BossDamageCompat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarratableEntry.NarrationPriority;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.client.gui.widget.ScrollPanel;
import net.minecraftforge.fml.ModList;
import java.util.ArrayList;
import java.util.List;

/** Localized, offline documentation; no world or server permission is required. */
public final class GuideScreen extends Screen {
    private static final String KEY = "luomuqu_boss_damage.guide.";
    public enum Page {
        USAGE("usage", List.of("start", "damage", "hud", "compass", "config", "troubleshooting")),
        CHANGELOG("changelog", List.of("v132", "v131", "v130", "v120", "v110", "v100"));

        final String id;
        final List<String> sections;
        Page(String id, List<String> sections) { this.id = id; this.sections = sections; }
        Component title() { return Component.m_237110_(KEY + id); }
    }

    private final Screen parent;
    private final Page page;
    private DocumentPanel panel;
    private Component metadata;

    public GuideScreen(Screen parent, Page page) {
        super(Component.m_237110_(KEY + "title"));
        this.parent = parent;
        this.page = page;
    }

    @Override protected void m_7856_() {
        float previousScroll = panel == null ? 0 : panel.scroll();
        String version = ModList.get().getModContainerById(BossDamageCompat.MOD_ID)
                .map(mod -> mod.getModInfo().getVersion().toString()).orElse("?");
        metadata = Component.m_237110_(KEY + "metadata", version, "Linxiaoyaa");
        int width = Math.min(580, f_96543_ - 24);
        int left = (f_96543_ - width) / 2;
        int tabWidth = Math.min(140, (width - 8) / 2);
        int tabLeft = f_96543_ / 2 - tabWidth - 4;
        for (Page target : Page.values()) {
            Button tab = m_142416_(Button.m_253074_(target.title(), button ->
                    f_96541_.m_91152_(new GuideScreen(parent, target)))
                    .m_252987_(tabLeft + target.ordinal() * (tabWidth + 8), 44, tabWidth, 20).m_253136_());
            tab.f_93623_ = target != page;
        }
        panel = m_142416_(new DocumentPanel(width, Math.max(36, f_96544_ - 122), 72, left));
        panel.scrollTo(previousScroll);
        m_142416_(Button.m_253074_(Component.m_237110_("gui.back"), button -> m_7379_())
                .m_252987_(f_96543_ / 2 - 100, f_96544_ - 28, 200, 20).m_253136_());
    }

    @Override public void m_88315_(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        m_280273_(graphics);
        graphics.m_280653_(f_96547_, f_96539_, f_96543_ / 2, 12, 0xFFFFFF);
        graphics.m_280653_(f_96547_, metadata, f_96543_ / 2, 27, 0xB4C4D8);
        graphics.m_280653_(f_96547_, Component.m_237110_(KEY + "scroll"), f_96543_ / 2, f_96544_ - 42, 0x97A5BB);
        super.m_88315_(graphics, mouseX, mouseY, partialTick);
    }

    @Override public boolean m_7933_(int key, int scanCode, int modifiers) {
        // GLFW Page Up / Page Down / Home / End. Leave Tab and arrow navigation to Screen.
        if (panel != null) {
            switch (key) {
                case 266 -> { panel.turnPage(-1); return true; }
                case 267 -> { panel.turnPage(1); return true; }
                case 268 -> { panel.scrollTo(0); return true; }
                case 269 -> { panel.scrollTo(Float.MAX_VALUE); return true; }
                default -> { }
            }
        }
        return super.m_7933_(key, scanCode, modifiers);
    }

    @Override public void m_7379_() { f_96541_.m_91152_(parent); }

    private record Line(FormattedCharSequence text, int offset, int color) { }

    private final class DocumentPanel extends ScrollPanel {
        private final List<Line> lines = new ArrayList<>();
        private int contentHeight;
        private boolean hovered;

        DocumentPanel(int width, int height, int top, int left) {
            super(GuideScreen.this.f_96541_, width, height, top, left, 8);
            int textWidth = width - border * 2 - 6; // Reserve the scrollbar and both margins.
            int y = 0;
            for (String section : page.sections) {
                String prefix = KEY + page.id + "." + section;
                y = append(Component.m_237110_(prefix + ".title"), y, textWidth, 0x9EBDFF) + 4;
                String body = Component.m_237110_(prefix + ".body").getString();
                for (String paragraph : body.split("\n", -1)) {
                    y = append(Component.m_237113_(paragraph), y, textWidth, 0xE0E6EF) + 5;
                }
                y += 7;
            }
            contentHeight = Math.max(height - border, y);
        }

        private int append(Component text, int y, int width, int color) {
            for (FormattedCharSequence line : f_96547_.m_92923_(text, width)) {
                lines.add(new Line(line, y, color));
                y += 12;
            }
            return y;
        }

        @Override protected int getContentHeight() { return contentHeight; }
        @Override protected int getScrollAmount() { return 36; }
        float scroll() { return scrollDistance; }
        void scrollTo(float value) { scrollDistance = Math.max(0, Math.min(value, contentHeight - height + border)); }
        void turnPage(int direction) { scrollTo(scrollDistance + direction * Math.max(12, height - 24)); }

        @Override public void m_88315_(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            // Keep previously drawn titles and buttons outside ScrollPanel's raw GL scissor.
            graphics.m_280262_();
            super.m_88315_(graphics, mouseX, mouseY, partialTick);
        }

        @Override protected void drawPanel(GuiGraphics graphics, int right, int y, Tesselator tessellator, int mouseX, int mouseY) {
            hovered = m_5953_(mouseX, mouseY);
            for (Line line : lines) {
                int lineY = y + line.offset();
                if (lineY + 12 >= top && lineY < bottom) {
                    graphics.m_280649_(f_96547_, line.text(), left + border, lineY, line.color(), false);
                }
            }
            // ScrollPanel uses a raw GL scissor. Flush buffered glyphs before it removes that scissor.
            graphics.m_280262_();
        }

        @Override public NarrationPriority m_142684_() { return hovered ? NarrationPriority.HOVERED : NarrationPriority.NONE; }
        @Override public void m_142291_(NarrationElementOutput output) {
            output.m_169146_(NarratedElementType.TITLE, page.title());
            output.m_169146_(NarratedElementType.USAGE, Component.m_237110_(KEY + "scroll"));
        }
    }
}
