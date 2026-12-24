package net.immortaldevs.bindcmd;

import net.immortaldevs.bindcmd.config.ConfigEntry;
import net.immortaldevs.bindcmd.config.ConfigLoader;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.server.ServerStartedEvent;

import java.util.List;

final class BindCmdServer {
    private static List<ConfigEntry> bindings = List.of();

    private BindCmdServer() {
    }

    static void init() {
        BindCmd.LOGGER.info("Initializing BindCommands dedicated server");

        ServerStartedEvent.BUS.addListener(event -> {
            MinecraftServer minecraftServer = event.getServer();
            ConfigLoader loader = new ConfigLoader(minecraftServer.getServerDirectory().toFile());
            bindings = loader.read();
            BindCmd.LOGGER.info("Loaded {} server binding entries from {}", bindings.size(), minecraftServer.getServerDirectory().toAbsolutePath());
        });

        EntityJoinLevelEvent.BUS.addListener(event -> {
            if (!(event.getEntity() instanceof ServerPlayer player)) return;
            Connection connection = player.connection.getConnection();
            if (!BindCmdForge.CHANNEL.isRemotePresent(connection)) return;

            BindCmd.LOGGER.debug("Sending ConfigPayload with {} entries to {}", bindings.size(), player.getName().getString());
            BindCmdForge.CHANNEL.send(new ConfigPayload(bindings), connection);
        });
    }
}
