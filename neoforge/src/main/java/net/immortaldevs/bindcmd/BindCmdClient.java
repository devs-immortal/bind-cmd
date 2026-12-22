package net.immortaldevs.bindcmd;

import net.immortaldevs.bindcmd.config.Config;
import net.immortaldevs.bindcmd.config.ModConfigScreen;
import net.immortaldevs.bindcmd.mixin.MinecraftServerAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(value = BindCmd.MOD_ID, dist = Dist.CLIENT)
public final class BindCmdClient {

    public BindCmdClient(IEventBus modBus, ModContainer container) {
        BindCmd.LOGGER.info("Initializing BindCommands client");
        container.registerExtensionPoint(IConfigScreenFactory.class, (_, parent) -> new ModConfigScreen(parent));

        modBus.addListener(BindCmdClient::registerPayloads);
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(Config::load));

        KeyMapping.Category category = new KeyMapping.Category(ConfigKey.CATEGORY_ID);
        KeyMapping configKey = ConfigKey.create(category);
        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            event.registerCategory(category);
            event.register(configKey);
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post _) -> ConfigKey.tick(Minecraft.getInstance(), configKey));

        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn _) -> onPlayerJoin(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut _) -> onPlayerDisconnect());
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(
                ConfigPayload.ID,
                ConfigPayload.CODEC,
                (payload, _) -> Config.setServerBindings(payload.config())
        );
    }

    private static void onPlayerJoin(Minecraft client) {
        BindCmd.LOGGER.info("Joined world and cleared server bindings");
        Config.clearServerBindings();
        if (client.getSingleplayerServer() != null && client.getSingleplayerServer().isSingleplayer()) {
            var server = client.getSingleplayerServer();
            var dir = ((MinecraftServerAccessor) server).getStorageSource().getLevelDirectory().path();
            Config.loadWorldConfig(dir);
        }
    }

    private static void onPlayerDisconnect() {
        BindCmd.LOGGER.info("Disconnected and cleared server bindings");
        Config.clearServerBindings();
    }
}
