package net.immortaldevs.bindcmd;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.immortaldevs.bindcmd.config.Config;
import net.minecraft.client.KeyMapping;

public final class BindCmdClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        BindCmd.LOGGER.info("Initializing BindCommands client");
        PayloadTypeRegistry.clientboundPlay().register(ConfigPayload.ID, ConfigPayload.CODEC);
        PayloadTypeRegistry.clientboundConfiguration().register(ConfigPayload.ID, ConfigPayload.CODEC);

        Config.load();

        KeyMapping configKey = KeyMappingHelper.registerKeyMapping(
                ConfigKey.create(KeyMapping.Category.register(ConfigKey.CATEGORY_ID))
        );
        ClientTickEvents.END_CLIENT_TICK.register(client -> ConfigKey.tick(client, configKey));

        ClientPlayConnectionEvents.JOIN.register((_, _, client) -> ClientConnection.onJoin(client));
        ClientPlayConnectionEvents.DISCONNECT.register((_, _) -> ClientConnection.onDisconnect());

        ClientPlayNetworking.registerGlobalReceiver(
                ConfigPayload.ID,
                (payload, _) -> Config.setServerBindings(payload.config())
        );
    }
}
