package net.immortaldevs.bindcmd;

import net.immortaldevs.bindcmd.config.Config;
import net.immortaldevs.bindcmd.config.ModConfigScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

final class BindCmdClient {
    private BindCmdClient() {
    }

    static void init(FMLJavaModLoadingContext context) {
        BindCmd.LOGGER.info("Initializing BindCommands client");
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory(ModConfigScreen::new));

        FMLClientSetupEvent.getBus(context.getModBusGroup()).addListener(event -> event.enqueueWork(Config::load));

        KeyMapping configKey = ConfigKey.create(KeyMapping.Category.register(ConfigKey.CATEGORY_ID));
        RegisterKeyMappingsEvent.BUS.addListener(event -> event.register(configKey));
        TickEvent.ClientTickEvent.Post.BUS.addListener(_ -> ConfigKey.tick(Minecraft.getInstance(), configKey));

        ClientPlayerNetworkEvent.LoggingIn.BUS.addListener(_ -> ClientConnection.onJoin(Minecraft.getInstance()));
        ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(_ -> ClientConnection.onDisconnect());
    }
}
