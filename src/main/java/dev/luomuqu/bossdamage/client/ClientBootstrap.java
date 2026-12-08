package dev.luomuqu.bossdamage.client;

import dev.luomuqu.bossdamage.network.DamageNetwork;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;

public final class ClientBootstrap {
    public static void initialize() {
        HudSettings.load(FMLPaths.CONFIGDIR.get().resolve("luomuqu-boss-damage-client.json"));
        DamageNetwork.setReceiver(BossDamageHud::receive);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(ClientBootstrap::registerOverlays);
        MinecraftForge.EVENT_BUS.addListener(BossDamageHud::tick);
        MinecraftForge.EVENT_BUS.addListener(BossDamageHud::logout);
        MinecraftForge.EVENT_BUS.addListener(GuideCommands::register);
        MinecraftForge.EVENT_BUS.addListener(GuideCommands::tick);
        MinecraftForge.EVENT_BUS.addListener(GuideCommands::logout);
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> new HudConfigScreen(parent)));
    }

    private static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("boss_damage_info", BossDamageHud::render);
    }
}
