package net.immortaldevs.bindcmd.config;

import com.google.common.collect.ImmutableList;
import com.mojang.blaze3d.platform.InputConstants;
import net.immortaldevs.bindcmd.BindSource;
import net.immortaldevs.bindcmd.CommandBinding;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.NonNull;

import java.util.List;

public final class BindingsListWidget extends ContainerObjectSelectionList<BindingsListWidget.BindingEntry> {
    final ModConfigScreen parent;
    private final Tooltip serverBindingTooltip = Tooltip.create(Component.translatable("text.bindcmd.config.server_setting"));
    private final Tooltip worldBindingTooltip = Tooltip.create(Component.translatable("text.bindcmd.config.world_setting"));

    public BindingsListWidget(ModConfigScreen parent, Minecraft client) {
        super(client, parent.width, parent.layout.getContentHeight(), parent.layout.getHeaderHeight(), 20);
        this.parent = parent;
        rebuildEntries();
    }

    public void update() {
        rebuildEntries();
    }

    private void rebuildEntries() {
        clearEntries();
        for (ModConfigScreen.DraftBinding draft : parent.draftBindings) {
            for (int i = 0; i < draft.commands.size(); i++) {
                addEntry(new BindingEntry(draft, null, i));
            }
        }
        for (CommandBinding binding : Config.getBindings()) {
            if (binding.getSource() == BindSource.CLIENT) {
                continue;
            }
            for (int i = 0; i < binding.commands.size(); i++) {
                addEntry(new BindingEntry(null, binding, i));
            }
        }
    }

    @Override
    public int scrollBarX() {
        return super.scrollBarX() + 15;
    }

    @Override
    public int getRowWidth() {
        return super.getRowWidth() + 32;
    }

    public class BindingEntry extends Entry<BindingEntry> {
        private final ModConfigScreen.DraftBinding draft;
        private final CommandBinding binding;
        private final int commandIndex;
        private final Button editButton;
        private final Button deleteButton;
        private final EditBox inputField;
        private boolean duplicate = false;

        private BindingEntry(ModConfigScreen.DraftBinding draft, CommandBinding binding, int commandIndex) {
            this.draft = draft;
            this.binding = binding;
            this.commandIndex = commandIndex;
            editButton = Button.builder(Component.empty(), button -> editButtonPressed())
                    .bounds(0, 0, 75, 20)
                    .build();
            deleteButton = Button.builder(Component.translatable("text.bindcmd.config.remove"), button -> deleteButtonPressed())
                    .bounds(0, 0, 50, 20)
                    .build();
            inputField = new EditBox(
                    Minecraft.getInstance().font,
                    0,
                    0,
                    124,
                    16,
                    keyLabel()
            );
            inputField.setResponder(this::inputFieldChanged);
            inputField.setMaxLength(256);
            inputField.setValue(commands().get(commandIndex));
            update();
        }

        private List<String> commands() {
            return draft != null ? draft.commands : binding.commands;
        }

        private Component keyLabel() {
            return draft != null ? draft.key.getDisplayName() : binding.getKey().getTranslatedKeyMessage();
        }

        private boolean isClient() {
            return draft != null;
        }

        private boolean isUnbound() {
            return draft != null ? InputConstants.UNKNOWN.equals(draft.key) : binding.getKey().isUnbound();
        }

        private void inputFieldChanged(String text) {
            if (draft != null && text != null && !text.trim().isEmpty()) {
                draft.commands.set(commandIndex, text);
            }
        }

        //? if >=26.4 {
        @Override
        public void extractContent(@NonNull GuiGraphicsExtractor graphics, boolean hovered) {
        //?} else {
        /*@Override
        public void extractContent(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float delta) {*/
        //?}
            Font font = BindingsListWidget.this.minecraft.font;
            int textWidth = getWidth() - editButton.getWidth() - deleteButton.getWidth() - 3;
            boolean isClient = isClient();
            Tooltip tooltip = null;
            if (!isClient && binding.getSource() == BindSource.SERVER) {
                tooltip = serverBindingTooltip;
            } else if (!isClient && binding.getSource() == BindSource.WORLD) {
                tooltip = worldBindingTooltip;
            }

            int x = getX();
            int y = getY();
            int height = getHeight();

            if (hovered || inputField.isFocused()) {
                inputField.setX(x - 4);
                inputField.setY(y + 4);
                inputField.setWidth(textWidth);
                inputField.setTooltip(tooltip);
                inputField.setEditable(isClient);
                //? if >=26.4 {
                inputField.extractRenderState(graphics);
                //?} else {
                /*inputField.extractRenderState(graphics, mouseX, mouseY, delta);*/
                //?}
            } else {
                int yPosition = y + height / 2 - 2;
                String text = cutString(commands().get(commandIndex), font, textWidth - 12);
                graphics.text(font, text, x, yPosition, -1);
            }

            editButton.setTooltip(tooltip);
            editButton.active = isClient;
            editButton.setX(x + getWidth() - editButton.getWidth() - deleteButton.getWidth() - 2);
            editButton.setY(y);

            deleteButton.setTooltip(tooltip);
            deleteButton.active = isClient;
            deleteButton.setX(x + getWidth() - deleteButton.getWidth());
            deleteButton.setY(y);
            //? if >=26.4 {
            deleteButton.extractRenderState(graphics);
            //?} else {
            /*deleteButton.extractRenderState(graphics, mouseX, mouseY, delta);*/
            //?}

            if (duplicate) {
                int j = editButton.getX() - 6;
                graphics.fill(j, y + 2, j + 3, y + height + 2, 0xFFFF0000);
            }

            //? if >=26.4 {
            editButton.extractRenderState(graphics);
            //?} else {
            /*editButton.extractRenderState(graphics, mouseX, mouseY, delta);*/
            //?}
        }

        @Override
        public @NonNull List<? extends GuiEventListener> children() {
            return ImmutableList.of(editButton, deleteButton, inputField);
        }

        @Override
        public @NonNull List<? extends NarratableEntry> narratables() {
            return ImmutableList.of(editButton, deleteButton, inputField);
        }

        public void update() {
            editButton.setMessage(keyLabel());
            duplicate = false;

            MutableComponent tooltip = Component.empty();
            if (!isUnbound()) {
                KeyMapping[] allKeys = BindingsListWidget.this.minecraft.options.keyMappings;
                for (KeyMapping keyBinding : allKeys) {
                    if (conflictsWith(keyBinding)) {
                        if (duplicate) {
                            tooltip.append(", ");
                        }

                        duplicate = true;
                        tooltip.append(keyBinding.getTranslatedKeyMessage());
                    }
                }
            }

            if (duplicate) {
                Component key = editButton.getMessage().copy().withStyle(ChatFormatting.WHITE);
                Component text = Component.translatable("controls.keybinds.duplicateKeybinds", tooltip);
                editButton.setMessage(Component.literal("[ ").append(key).append(" ]").withStyle(ChatFormatting.YELLOW));
                editButton.setTooltip(Tooltip.create(text));
            } else {
                editButton.setTooltip(null);
            }

            if (draft != null && BindingsListWidget.this.parent.getSelectedBinding() == draft) {
                Component key = editButton.getMessage().copy().withStyle(ChatFormatting.WHITE, ChatFormatting.UNDERLINE);
                editButton.setMessage(Component.literal("> ").append(key).append(" <").withStyle(ChatFormatting.YELLOW));
            }
        }

        private boolean conflictsWith(KeyMapping keyBinding) {
            if (draft != null) {
                //? if >=26.2 {
                return keyBinding.matches(draft.key);
                //?} else {
                /*return keyBinding.saveString().equals(draft.key.getName());*/
                //?}
            }
            return keyBinding != binding.getKey() && binding.getKey().same(keyBinding);
        }

        private void editButtonPressed() {
            if (draft == null) {
                return;
            }
            BindingsListWidget.this.parent.setSelectedBinding(draft);
            BindingsListWidget.this.update();
        }

        private void deleteButtonPressed() {
            if (draft == null) {
                return;
            }
            draft.commands.remove(commandIndex);
            if (draft.commands.isEmpty()) {
                parent.draftBindings.remove(draft);
            }

            BindingsListWidget list = BindingsListWidget.this;
            list.parent.clearSelectedBinding();
            list.setScrollAmount(list.scrollAmount() - 20);

            list.update();
        }

        private String cutString(String text, Font font, int maxWidth) {
            int width = font.width(text);
            if (width <= maxWidth) {
                return text;
            }
            int len = text.length();
            while (width > maxWidth && len > 0) {
                len--;
                width = font.width(text.substring(0, len));
            }
            return text.substring(0, len) + "…";
        }
    }
}
