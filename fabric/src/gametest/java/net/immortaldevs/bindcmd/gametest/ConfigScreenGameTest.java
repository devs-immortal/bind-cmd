package net.immortaldevs.bindcmd.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.immortaldevs.bindcmd.BindSource;
import net.immortaldevs.bindcmd.CommandBinding;
import net.immortaldevs.bindcmd.config.BindingsListWidget;
import net.immortaldevs.bindcmd.config.Config;
import net.immortaldevs.bindcmd.config.ConfigEntry;
import net.immortaldevs.bindcmd.config.ConfigLoader;
import net.immortaldevs.bindcmd.config.ModConfigScreen;
import net.immortaldevs.bindcmd.mixin.KeyMappingAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonInfo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static net.immortaldevs.bindcmd.BindCmd.LOGGER;

@SuppressWarnings("UnstableApiUsage")
public class ConfigScreenGameTest implements FabricClientGameTest {
    private static final String ADD_COMMAND_KEY = "text.bindcmd.config.add_command";
    private static final String DONE_KEY = "gui.done";
    static final List<ConfigEntry> INITIAL_BINDINGS = List.of(
            new ConfigEntry("key.keyboard.f6", "/draft-before"),
            new ConfigEntry("key.keyboard.f7", "/draft-delete"),
            new ConfigEntry("key.keyboard.f8", "/draft-rebind")
    );
    static final List<ConfigEntry> COMMITTED_BINDINGS = List.of(
            new ConfigEntry("key.keyboard.f6", "/draft-after"),
            new ConfigEntry("key.keyboard.f9", "/draft-rebind"),
            new ConfigEntry("key.keyboard.f10", "/draft-added")
    );

    @Override
    public void runTest(ClientGameTestContext context) {
        LOGGER.info("gametest ConfigScreenGameTest started");
        withFixture(context, lastScreen -> {
            openConfigScreen(context, lastScreen);
            editDraft(context);
            assertSavedBindings(context, INITIAL_BINDINGS);

            context.clickScreenButton(DONE_KEY);
            context.waitFor(client -> getScreen(client) == lastScreen);

            context.runOnClient(_ -> assertActiveBindings(COMMITTED_BINDINGS));
            assertSavedBindings(context, COMMITTED_BINDINGS);
        });
        LOGGER.info("gametest ConfigScreenGameTest passed");
    }

    static void editDraft(ClientGameTestContext context) {
        context.runOnClient(client -> {
            BindingsListWidget list = findBindingsList(currentScreen(client));
            inputField(entryForCommand(list, "/draft-before")).setValue("/draft-after");
            entryForCommand(list, "/draft-after");
            assertActiveBindings(INITIAL_BINDINGS);

            int entriesBefore = list.children().size();
            pressButton(deleteButton(entryForCommand(list, "/draft-delete")));
            if (list.children().size() != entriesBefore - 1 || hasCommand(list, "/draft-delete")) {
                throw new AssertionError("deleted command is still present in the draft rows");
            }
            assertActiveBindings(INITIAL_BINDINGS);
            pressButton(editButton(entryForCommand(list, "/draft-rebind")));
        });
        context.getInput().pressKey(InputConstants.getKey("key.keyboard.f9"));
        context.runOnClient(client -> {
            assertDraftKey(currentScreen(client), "/draft-rebind", "key.keyboard.f9");
            assertActiveBindings(INITIAL_BINDINGS);
        });

        int entriesBefore = context.computeOnClient(client -> findBindingsList(currentScreen(client)).children().size());
        context.clickScreenButton(ADD_COMMAND_KEY);
        context.runOnClient(client -> {
            BindingsListWidget list = findBindingsList(currentScreen(client));
            if (list.children().size() != entriesBefore + 1) {
                throw new AssertionError("Add Command did not add a draft row");
            }
            BindingsListWidget.BindingEntry added = lastEntry(list);
            inputField(added).setValue("/draft-added");
            assertActiveBindings(INITIAL_BINDINGS);
            pressButton(editButton(added));
        });
        context.getInput().pressKey(InputConstants.getKey("key.keyboard.f10"));
        context.runOnClient(client -> {
            ModConfigScreen screen = currentScreen(client);
            for (ConfigEntry entry : COMMITTED_BINDINGS) {
                assertDraftKey(screen, entry.value(), entry.key());
            }
            if (screen.isCapturingKey()) {
                throw new AssertionError("key capture must finish before Done or Escape");
            }
            assertActiveBindings(INITIAL_BINDINGS);
        });
    }

    static void assertActiveBindings(List<ConfigEntry> expected) {
        List<ConfigEntry> actual = new ArrayList<>();
        for (CommandBinding binding : Config.getBindings()) {
            if (binding.getSource() == BindSource.CLIENT) {
                for (String command : binding.commands) {
                    actual.add(new ConfigEntry(binding.getTranslationKey(), command));
                }
            }
        }
        if (!expected.equals(actual)) {
            throw new AssertionError("active client bindings differ: expected " + expected + ", found " + actual);
        }
        for (String key : Stream.concat(INITIAL_BINDINGS.stream(), COMMITTED_BINDINGS.stream())
                .map(ConfigEntry::key).distinct().toList()) {
            List<String> commands = Config.getBindings().stream()
                    .filter(binding -> binding.getTranslationKey().equals(key))
                    .flatMap(binding -> binding.commands.stream()).toList();
            if (!commands.equals(Config.getCommands(key))) {
                throw new AssertionError("active commands for " + key + " differ: expected "
                        + commands + ", found " + Config.getCommands(key));
            }
        }
    }

    static void assertSavedBindings(ClientGameTestContext context, List<ConfigEntry> expected) {
        List<ConfigEntry> actual = context.computeOnClient(client -> new ConfigLoader(client.gameDirectory).read());
        if (!expected.equals(actual)) {
            throw new AssertionError("saved bindings differ: expected " + expected + ", found " + actual);
        }
    }

    static void withFixture(ClientGameTestContext context, Consumer<Screen> test) {
        Screen lastScreen = context.computeOnClient(ConfigScreenGameTest::getScreen);
        if (lastScreen == null) {
            throw new AssertionError("expected a non-null initial screen to use as the parent screen");
        }
        List<CommandBinding> originalBindings = context.computeOnClient(_ -> Config.getBindings().stream()
                .filter(binding -> binding.getSource() == BindSource.CLIENT).toList());
        Map<String, KeyMapping> originalKeys = context.computeOnClient(_ -> new HashMap<>(KeyMappingAccessor.getAll()));
        Path configPath = context.computeOnClient(client -> client.gameDirectory.toPath().resolve("config/bind_cmd.ini"));
        byte[] originalFile = readSavedConfig(configPath);
        try {
            context.runOnClient(_ -> {
                originalBindings.forEach(Config::remove);
                for (ConfigEntry entry : INITIAL_BINDINGS) {
                    Config.add(new CommandBinding(List.of(entry.value()), entry.key(), BindSource.CLIENT));
                }
                if (!Config.save()) {
                    throw new AssertionError("could not save the initial UI test fixture");
                }
            });
            test.accept(lastScreen);
        } finally {
            try {
                context.runOnClient(client -> {
                    setScreen(client, lastScreen);
                    for (CommandBinding binding : new ArrayList<>(Config.getBindings())) {
                        if (binding.getSource() == BindSource.CLIENT) {
                            Config.remove(binding);
                        }
                    }
                    originalBindings.forEach(Config::add);
                    KeyMappingAccessor.getAll().clear();
                    KeyMappingAccessor.getAll().putAll(originalKeys);
                    KeyMapping.resetMapping();
                });
            } finally {
                try {
                    if (originalFile == null) {
                        Files.deleteIfExists(configPath);
                    } else {
                        Files.write(configPath, originalFile);
                    }
                } catch (IOException e) {
                    throw new UncheckedIOException("could not restore the config file after UI test", e);
                }
            }
        }
    }

    private static byte[] readSavedConfig(Path path) {
        try {
            return Files.readAllBytes(path);
        } catch (NoSuchFileException e) {
            return null;
        } catch (IOException e) {
            throw new UncheckedIOException("could not preserve the config file before UI test", e);
        }
    }

    static void openConfigScreen(ClientGameTestContext context, Screen lastScreen) {
        context.setScreen(() -> new ModConfigScreen(lastScreen));
        context.waitForScreen(ModConfigScreen.class);
        context.waitTick();
    }

    static ModConfigScreen currentScreen(Minecraft client) {
        if (getScreen(client) instanceof ModConfigScreen screen) {
            return screen;
        }
        throw new AssertionError("expected config screen, found " + getScreen(client));
    }

    private static Screen getScreen(Minecraft client) {
        //? if >=26.2 {
        return client.gui.screen();
        //?} else {
        /*return client.screen;*/
        //?}
    }

    private static void setScreen(Minecraft client, Screen screen) {
        //? if >=26.2 {
        client.gui.setScreen(screen);
        //?} else {
        /*client.setScreen(screen);*/
        //?}
    }

    private static BindingsListWidget findBindingsList(ModConfigScreen screen) {
        for (GuiEventListener child : screen.children()) {
            if (child instanceof BindingsListWidget list) {
                return list;
            }
        }
        throw new AssertionError("list widget not found in screen.children()");
    }

    private static BindingsListWidget.BindingEntry entryForCommand(BindingsListWidget list, String command) {
        for (BindingsListWidget.BindingEntry entry : list.children()) {
            if (inputField(entry).getValue().equals(command)) {
                return entry;
            }
        }
        throw new AssertionError("draft row not found for " + command);
    }

    private static boolean hasCommand(BindingsListWidget list, String command) {
        return list.children().stream().anyMatch(entry -> inputField(entry).getValue().equals(command));
    }

    private static void assertDraftKey(ModConfigScreen screen, String command, String key) {
        String label = editButton(entryForCommand(findBindingsList(screen), command)).getMessage().getString();
        String expected = InputConstants.getKey(key).getDisplayName().getString();
        if (!label.contains(expected)) {
            throw new AssertionError("draft key label for " + command + " is " + label + ", expected " + expected);
        }
    }

    private static BindingsListWidget.BindingEntry lastEntry(BindingsListWidget list) {
        List<? extends GuiEventListener> entries = list.children();
        if (entries.isEmpty()) {
            throw new AssertionError("bindings list has no entries");
        }
        return (BindingsListWidget.BindingEntry) entries.getLast();
    }

    private static Button editButton(BindingsListWidget.BindingEntry entry) {
        return (Button) entry.children().getFirst();
    }

    private static Button deleteButton(BindingsListWidget.BindingEntry entry) {
        return (Button) entry.children().get(1);
    }

    private static EditBox inputField(BindingsListWidget.BindingEntry entry) {
        return (EditBox) entry.children().get(2);
    }

    private static void pressButton(Button button) {
        button.onPress(new MouseButtonInfo(InputConstants.UNKNOWN.getValue(), 0));
    }
}
