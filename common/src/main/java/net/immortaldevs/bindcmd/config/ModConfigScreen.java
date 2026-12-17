package net.immortaldevs.bindcmd.config;

import com.mojang.blaze3d.platform.InputConstants;
import net.immortaldevs.bindcmd.BindCmd;
import net.immortaldevs.bindcmd.BindSource;
import net.immortaldevs.bindcmd.CommandBinding;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;

public final class ModConfigScreen extends OptionsSubScreen {
    final List<DraftBinding> draftBindings = new ArrayList<>();
    private DraftBinding selectedBinding;
    private BindingsListWidget bindingsList;

    public ModConfigScreen(Screen lastScreen) {
        super(lastScreen, null, Component.translatable("text.bindcmd.config.title"));
        for (CommandBinding binding : Config.getBindings()) {
            if (binding.getSource() == BindSource.CLIENT) {
                draftBindings.add(new DraftBinding(binding.commands, binding.getTranslationKey()));
            }
        }
    }

    void setSelectedBinding(DraftBinding binding) {
        selectedBinding = binding;
    }

    DraftBinding getSelectedBinding() {
        return selectedBinding;
    }

    void clearSelectedBinding() {
        selectedBinding = null;
    }

    public boolean isCapturingKey() {
        return selectedBinding != null;
    }

    @Override
    protected void addContents() {
        bindingsList = layout.addToContents(new BindingsListWidget(this, minecraft));
    }

    @Override
    protected void addOptions() {
    }

    @Override
    protected void addTitle() {
        layout.addTitleHeader(Component.translatable("text.bindcmd.config.title"), font);
    }

    @Override
    protected void addFooter() {
        Button addButton = Button.builder(Component.translatable("text.bindcmd.config.add_command"), _ -> addButtonPressed()).build();
        Button doneButton = Button.builder(CommonComponents.GUI_DONE, _ -> doneButtonPressed()).build();

        LinearLayout footer = layout.addToFooter(LinearLayout.horizontal().spacing(8));
        footer.addChild(addButton);
        footer.addChild(doneButton);
    }

    @Override
    protected void repositionElements() {
        layout.arrangeElements();
        bindingsList.updateSize(width, layout);
    }

    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent click, boolean doubled) {
        if (selectedBinding != null) {
            selectedBinding.key = InputConstants.Type.MOUSE.getOrCreate(click.button());
            clearSelectedBinding();
            bindingsList.update();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(@NonNull KeyEvent input) {
        if (selectedBinding != null) {
            selectedBinding.key = input.isEscape() ? InputConstants.UNKNOWN : InputConstants.getKey(input);
            clearSelectedBinding();
            bindingsList.update();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void onClose() {
        BindCmd.LOGGER.info("Config screen closed without applying draft changes");
        super.onClose();
    }

    private void doneButtonPressed() {
        List<CommandBinding> applied = new ArrayList<>(draftBindings.size());
        for (DraftBinding draft : draftBindings) {
            applied.add(new CommandBinding(draft.commands, draft.key.getName(), BindSource.CLIENT));
        }
        Config.applyClientBindings(applied);
        Config.save();
        //? if >=26.2 {
        minecraft.gui.setScreen(lastScreen);
        //?} else {
        /*minecraft.setScreen(lastScreen);*/
        //?}
    }

    private void addButtonPressed() {
        draftBindings.add(new DraftBinding(List.of("/")));
        bindingsList.update();
    }

    static final class DraftBinding {
        final List<String> commands;
        InputConstants.Key key;

        DraftBinding(List<String> commands) {
            this(commands, InputConstants.UNKNOWN);
        }

        DraftBinding(List<String> commands, String translationKey) {
            this(commands, InputConstants.getKey(translationKey));
        }

        DraftBinding(List<String> commands, InputConstants.Key key) {
            this.commands = new ArrayList<>(commands);
            this.key = key;
        }
    }
}
