package net.immortaldevs.bindcmd;

import net.immortaldevs.bindcmd.config.ConfigEntry;
import net.immortaldevs.bindcmd.config.ConfigLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;

@Mod(value = BindCmd.MOD_ID, dist = Dist.DEDICATED_SERVER)
public final class BindCmdServer {
    private static List<ConfigEntry> bindings = List.of();

    public BindCmdServer(IEventBus modBus) {
        BindCmd.LOGGER.info("Initializing BindCommands dedicated server");
        modBus.addListener((RegisterPayloadHandlersEvent event) ->
                event.registrar("1").optional().playToClient(ConfigPayload.ID, ConfigPayload.CODEC));

        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
            MinecraftServer minecraftServer = event.getServer();
            ConfigLoader loader = new ConfigLoader(minecraftServer.getServerDirectory().toFile());
            bindings = loader.read();
            BindCmd.LOGGER.info("Loaded {} server binding entries from {}", bindings.size(), minecraftServer.getServerDirectory().toAbsolutePath());
        });

        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent event) -> {
            if (!(event.getEntity() instanceof ServerPlayer player)) return;
            if (!player.connection.hasChannel(ConfigPayload.ID)) return;

            ConfigPayload payload = new ConfigPayload(bindings);
            BindCmd.LOGGER.debug("Sending ConfigPayload with {} entries to {}", bindings.size(), player.getName().getString());
            PacketDistributor.sendToPlayer(player, payload);
        });
    }
}
