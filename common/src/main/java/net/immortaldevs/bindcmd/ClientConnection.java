package net.immortaldevs.bindcmd;

import net.immortaldevs.bindcmd.config.Config;
import net.immortaldevs.bindcmd.mixin.MinecraftServerAccessor;
import net.minecraft.client.Minecraft;

public final class ClientConnection {
    private ClientConnection() {
    }

    public static void onJoin(Minecraft client) {
        BindCmd.LOGGER.info("Joined world and cleared server bindings");
        Config.clearServerBindings();
        if (client.getSingleplayerServer() != null && client.getSingleplayerServer().isSingleplayer()) {
            var server = client.getSingleplayerServer();
            var dir = ((MinecraftServerAccessor) server).getStorageSource().getLevelDirectory().path();
            Config.loadWorldConfig(dir);
        }
    }

    public static void onDisconnect() {
        BindCmd.LOGGER.info("Disconnected and cleared server bindings");
        Config.clearServerBindings();
    }
}
