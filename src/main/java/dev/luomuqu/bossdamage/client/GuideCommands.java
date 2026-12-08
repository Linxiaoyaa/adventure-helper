package dev.luomuqu.bossdamage.client;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.event.TickEvent;

/** Client commands work without cheats or a matching server-side mod. */
public final class GuideCommands {
    private static GuideScreen.Page pending;
    private GuideCommands() { }

    public static void register(RegisterClientCommandsEvent event) {
        var root = event.getDispatcher().register(LiteralArgumentBuilder.<CommandSourceStack>literal("adventurehelper")
                .executes(context -> open(GuideScreen.Page.USAGE))
                .then(LiteralArgumentBuilder.<CommandSourceStack>literal("changelog")
                        .executes(context -> open(GuideScreen.Page.CHANGELOG))));
        // Preserve the original command for existing players and guides.
        event.getDispatcher().register(LiteralArgumentBuilder.<CommandSourceStack>literal("luomuquhelp")
                .executes(context -> open(GuideScreen.Page.USAGE)).redirect(root));
    }

    private static int open(GuideScreen.Page page) {
        // ChatScreen closes itself after executing a command. Open on the following tick.
        pending = page;
        return 1;
    }

    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || pending == null) return;
        GuideScreen.Page page = pending;
        pending = null;
        Minecraft minecraft = Minecraft.m_91087_();
        if (minecraft.f_91074_ != null && minecraft.f_91073_ != null) {
            minecraft.m_91152_(new GuideScreen(null, page));
        }
    }

    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { pending = null; }
}
