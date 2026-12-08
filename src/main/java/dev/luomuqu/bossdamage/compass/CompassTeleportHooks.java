package dev.luomuqu.bossdamage.compass;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class CompassTeleportHooks {
    private CompassTeleportHooks() {}

    public static boolean canTeleport(boolean original, MinecraftServer server, Player player) {
        return original || (CompassTeleportConfig.enabled() && server != null && player instanceof ServerPlayer);
    }
}
