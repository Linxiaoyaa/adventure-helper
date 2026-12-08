package dev.luomuqu.bossdamage.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class HudConfigScreen extends Screen {
    private static final String KEY = "luomuqu_boss_damage.config.";
    private final Screen parent;
    private boolean saveFailed;
    private int top;

    public HudConfigScreen(Screen parent) { super(Component.m_237110_(KEY + "title")); this.parent = parent; }

    @Override protected void m_7856_() {
        top = Math.max(4, (f_96544_ - 216) / 2);
        int x = f_96543_ / 2 - 120;
        m_142416_(Button.m_253074_(toggle("conversion", HudSettings.current().showConversionNotifications), button -> {
            HudSettings.current().showConversionNotifications = !HudSettings.current().showConversionNotifications;
            button.m_93666_(toggle("conversion", HudSettings.current().showConversionNotifications));
            persist();
        }).m_252987_(x, top + 28, 240, 20).m_253136_());
        m_142416_(Button.m_253074_(toggle("monster", HudSettings.current().showMonsterInfo), button -> {
            HudSettings.current().showMonsterInfo = !HudSettings.current().showMonsterInfo;
            button.m_93666_(toggle("monster", HudSettings.current().showMonsterInfo));
            persist();
        }).m_252987_(x, top + 52, 240, 20).m_253136_());
        m_142416_(Button.m_253074_(Component.m_237110_(KEY + "duration", HudSettings.current().notificationSeconds), button -> {
            HudSettings.current().notificationSeconds = HudSettings.current().notificationSeconds >= 10 ? 3 : HudSettings.current().notificationSeconds + 1;
            button.m_93666_(Component.m_237110_(KEY + "duration", HudSettings.current().notificationSeconds));
            persist();
        }).m_252987_(x, top + 76, 240, 20).m_253136_());
        m_142416_(Button.m_253074_(Component.m_237110_(KEY + "move_up"), button -> {
            HudSettings.current().topOffset = Math.max(0, HudSettings.current().topOffset - 20); persist();
        }).m_252987_(x, top + 100, 116, 20).m_253136_());
        m_142416_(Button.m_253074_(Component.m_237110_(KEY + "move_down"), button -> {
            HudSettings.current().topOffset = Math.min(1000, HudSettings.current().topOffset + 20); persist();
        }).m_252987_(x + 124, top + 100, 116, 20).m_253136_());
        m_142416_(Button.m_253074_(GuideScreen.Page.USAGE.title(), button ->
                f_96541_.m_91152_(new GuideScreen(this, GuideScreen.Page.USAGE)))
                .m_252987_(x, top + 156, 116, 20).m_253136_());
        m_142416_(Button.m_253074_(GuideScreen.Page.CHANGELOG.title(), button ->
                f_96541_.m_91152_(new GuideScreen(this, GuideScreen.Page.CHANGELOG)))
                .m_252987_(x + 124, top + 156, 116, 20).m_253136_());
        m_142416_(Button.m_253074_(Component.m_237110_("gui.done"), button -> m_7379_())
                .m_252987_(x, top + 184, 240, 20).m_253136_());
    }

    private Component toggle(String option, boolean enabled) {
        return Component.m_237110_(KEY + option, Component.m_237110_(enabled ? "options.on" : "options.off"));
    }
    private void persist() { saveFailed = !HudSettings.save(); BossDamageHud.settingsChanged(); }
    @Override public void m_88315_(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        m_280273_(graphics);
        graphics.m_280653_(f_96547_, f_96539_, f_96543_ / 2, top + 8, 0xFFFFFF);
        graphics.m_280653_(f_96547_, Component.m_237110_(KEY + "position", HudSettings.current().topOffset), f_96543_ / 2, top + 126, 0xB4C4D8);
        if (saveFailed) graphics.m_280653_(f_96547_, Component.m_237110_(KEY + "save_failed"), f_96543_ / 2, top + 140, 0xFF7777);
        super.m_88315_(graphics, mouseX, mouseY, partialTick);
    }
    @Override public void m_7379_() { f_96541_.m_91152_(parent); }
}
