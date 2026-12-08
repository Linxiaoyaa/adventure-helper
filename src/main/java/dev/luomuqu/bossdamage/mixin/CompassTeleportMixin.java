package dev.luomuqu.bossdamage.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Optional targets; their shared permission result controls both UI sync and server teleport handling. */
@Pseudo
@Mixin(targets = {
        "com.chaosthedude.explorerscompass.util.PlayerUtils",
        "com.chaosthedude.naturescompass.util.PlayerUtils"
}, remap = false, priority = 1)
public abstract class CompassTeleportMixin {}
