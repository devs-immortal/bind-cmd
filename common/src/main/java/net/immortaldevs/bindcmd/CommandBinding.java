package net.immortaldevs.bindcmd;

import com.mojang.blaze3d.platform.InputConstants;
import net.immortaldevs.bindcmd.mixin.KeyMappingAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

public class CommandBinding {
    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(
            Identifier.fromNamespaceAndPath("bindcmd", "category")
    );

    private static final String CANONICAL_UNBOUND_KEY = "key.keyboard.unknown";

    public List<String> commands;

    private BindSource source = BindSource.CLIENT;
    private KeyMapping key;

    public CommandBinding(List<String> commands, KeyMapping key) {
        this.commands = new ArrayList<>(commands);
        this.key = key;
    }

    public CommandBinding(List<String> commands) {
        this(commands, createKeyMapping(CANONICAL_UNBOUND_KEY));
    }

    public CommandBinding(List<String> commands, String translationKey, BindSource source) {
        this(commands);
        this.source = source;
        this.key = createKeyMapping(translationKey);
    }

    private static KeyMapping createKeyMapping(String translationKey) {
        InputConstants.Key keyFromTranslation;
        try {
            keyFromTranslation = InputConstants.getKey(translationKey);
        } catch (IllegalArgumentException | StringIndexOutOfBoundsException e) {
            BindCmd.LOGGER.warn("Invalid key name '{}'; binding falls back to unbound", translationKey, e);
            translationKey = CANONICAL_UNBOUND_KEY;
            keyFromTranslation = InputConstants.UNKNOWN;
        }
        int keyCode = keyFromTranslation.getValue();
        //? if >=26.3 {
        InputConstants.Type type = translationKey.startsWith("key.mouse") ? InputConstants.Type.MOUSE : InputConstants.Type.KEYBOARD;
        //?} else {
        /*InputConstants.Type type = translationKey.startsWith("key.mouse") ? InputConstants.Type.MOUSE : InputConstants.Type.KEYSYM;*/
        //?}
        return new KeyMapping(translationKey, type, keyCode, CATEGORY);
    }

    public CommandBinding(String command) {
        this(List.of(command), createKeyMapping(CANONICAL_UNBOUND_KEY));
    }

    public KeyMapping getKey() {
        return this.key;
    }

    public BindSource getSource() {
        return this.source;
    }

    public String getTranslationKey() {
        return this.key.saveString();
    }

    public void setBoundKey(KeyEvent keyInput) {
        unbind();
        InputConstants.Key inpuKey = keyInput.isEscape() ? InputConstants.UNKNOWN : InputConstants.getKey(keyInput);
        key = new KeyMapping(inpuKey.getName(), inpuKey.getValue(), CATEGORY);
    }

    public void setBoundMouse(int button) {
        unbind();
        InputConstants.Key inpuKey = InputConstants.Type.MOUSE.getOrCreate(button);
        key = new KeyMapping(inpuKey.getName(), InputConstants.Type.MOUSE, inpuKey.getValue(), CATEGORY);
    }

    public void unbind() {
        KeyMappingAccessor.getAll().remove(getTranslationKey());
        KeyMapping.resetMapping();
    }
}
