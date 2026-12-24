package net.immortaldevs.bindcmd;

import com.mojang.blaze3d.platform.InputConstants;
import net.immortaldevs.bindcmd.config.ModConfigScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

public final class ConfigKey {
    public static final String NAME = "key.bindcmd.config";
    public static final Identifier CATEGORY_ID = Identifier.fromNamespaceAndPath("bindcmd", "category");

    private ConfigKey() {
    }

    public static KeyMapping create(KeyMapping.Category category) {
        return new KeyMapping(NAME, InputConstants.UNKNOWN.getValue(), category);
    }

    public static void tick(Minecraft client, KeyMapping key) {
        while (key.consumeClick()) {
            if (currentScreen(client) == null) {
                client.gui.setScreen(new ModConfigScreen(null));
            }
        }
    }

    private static Screen currentScreen(Minecraft client) {
        //$ current_screen
        return client.gui.screen();
    }
}
