package dev.luomuqu.bossdamage;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import dev.luomuqu.bossdamage.network.DamageNetwork;
import dev.luomuqu.bossdamage.client.ClientBootstrap;
import dev.luomuqu.bossdamage.compass.CompassTeleportConfig;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(BossDamageCompat.MOD_ID)
public final class BossDamageCompat {
    public static final String MOD_ID = "luomuqu_boss_damage";
    public static final Logger LOGGER = LogManager.getLogger("LuomuquBossDamage");

    public BossDamageCompat() {
        DamageConfig.load(FMLPaths.CONFIGDIR.get().resolve("luomuqu-boss-damage.json"));
        CompassTeleportConfig.load(FMLPaths.CONFIGDIR.get().resolve("luomuqu-compass-teleport.json"));
        DamageNetwork.init();
        if (FMLEnvironment.dist == Dist.CLIENT) ClientBootstrap.initialize();
        LOGGER.info("Boss damage compatibility enabled={}, playerAttacksOnly={}, ignoreCataclysmRangeLimit={}",
                DamageConfig.current().enabled, DamageConfig.current().playerAttacksOnly,
                DamageConfig.current().ignoreCataclysmRangeLimit);
        LOGGER.info("Compass teleport without cheats={}", CompassTeleportConfig.enabled());
    }
}
