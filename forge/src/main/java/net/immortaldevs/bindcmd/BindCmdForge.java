package net.immortaldevs.bindcmd;

import net.immortaldevs.bindcmd.config.Config;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;

@Mod(BindCmd.MOD_ID)
public final class BindCmdForge {
    static final Channel<CustomPacketPayload> CHANNEL = ChannelBuilder.named(ConfigPayload.ID.id())
            .networkProtocolVersion(1)
            .optional()
            .payloadChannel()
            .play()
            .clientbound()
            .addMain(ConfigPayload.ID, ConfigPayload.CODEC.cast(), (payload, _) -> Config.setServerBindings(payload.config()))
            .build();

    public BindCmdForge(FMLJavaModLoadingContext context) {
        if (FMLEnvironment.dist.isClient()) {
            BindCmdClient.init(context);
        } else {
            BindCmdServer.init();
        }
    }
}
