package org.sawiq.anybind.gui.editor;

import com.mojang.blaze3d.platform.InputConstants;
import org.sawiq.anybind.bind.Bind;
import org.sawiq.anybind.bind.Modifier;
import org.sawiq.anybind.bind.action.Action;
import org.sawiq.anybind.bind.action.ActionType;
import org.sawiq.anybind.client.gui.UiColors;
import org.sawiq.anybind.config.BindConfig;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

public final class BindEditorForm {

    private static final int NAME_MAX_LENGTH = 64;
    private static final int FIELD_TEXT_COLOR = 0xFFE0E0E0;

    private final Bind bind;
    private final Font font;
    private final BindEditorRows rows;
    private final int formWidth;
    private final Runnable rebuildScreen;

    private EditBox nameField;
    private EditBox keybindIdField;
    private Button keyButton;
    private ActionEditorForm actionEditor;
    private boolean isCapturingKey;

    public BindEditorForm(
            Minecraft client,
            Bind bind,
            Font font,
            BindEditorRows rows,
            int formWidth,
            BooleanSupplier isScreenActive,
            Runnable rebuildScreen
    ) {
        this.bind = bind;
        this.font = font;
        this.rows = rows;
        this.formWidth = formWidth;
        this.rebuildScreen = rebuildScreen;
        buildRows(client, isScreenActive);
    }

    public boolean handleKeyCapture(int keyCode, String keyTranslation, int modifiers) {
        if (!isCapturingKey) {
            return false;
        }
        if (keyCode == InputConstants.KEY_ESCAPE) {
            finishKeyCapture();
            return true;
        }
        if (!Modifier.isModifierKey(keyCode)) {
            bind.addKeyTranslation(keyTranslation);
            applyModifiers(modifiers);
            finishKeyCapture();
        }
        return true;
    }

    public boolean handleMouseCapture(String keyTranslation, int modifiers) {
        if (!isCapturingKey) {
            return false;
        }
        bind.addKeyTranslation(keyTranslation);
        applyModifiers(modifiers);
        finishKeyCapture();
        return true;
    }

    public boolean isCapturingKey() {
        return isCapturingKey;
    }

    public boolean hasValidKeybindId() {
        return keybindIdProblem(keybindIdField.getValue().trim()) == null;
    }

    public void flush() {
        bind.setName(nameField.getValue());
        bind.setKeybindId(keybindIdField.getValue());
        actionEditor.flush();
    }

    private void buildRows(Minecraft client, BooleanSupplier isScreenActive) {
        nameField = textField(bind.getName(), Component.translatable("anybind.placeholder.name"));
        Button enabledButton = Button.builder(enabledLabel(), button -> {
            bind.setEnabled(!bind.isEnabled());
            button.setMessage(enabledLabel());
            button.setTooltip(enabledTooltip());
        }).bounds(0, 0, 82, 20).tooltip(enabledTooltip()).build();
        rows.addTextInput(Component.translatable("anybind.edit.name"), nameField, formWidth, enabledButton);

        keybindIdField = textField(bind.getKeybindId(), Component.translatable("anybind.placeholder.keybind_id"));
        keybindIdField.setResponder(value -> showKeybindIdState());
        showKeybindIdState();
        Button copyButton = Button.builder(Component.translatable("anybind.edit.copy"), button -> {
            client.keyboardHandler.setClipboard(keybindComponentJson());
            button.setMessage(UiColors.success(Component.translatable("anybind.edit.copied")));
        }).bounds(0, 0, 82, 20).tooltip(Tooltip.create(Component.translatable("anybind.tooltip.copy_keybind"))).build();
        rows.addTextInput(Component.translatable("anybind.edit.keybind_id"), keybindIdField, formWidth, copyButton);
        rows.addHelp(Component.translatable("anybind.help.keybind_id"), formWidth);

        keyButton = Button.builder(keyLabel(), button -> {
            isCapturingKey = true;
            keyButton.setMessage(UiColors.warning(Component.translatable("anybind.edit.press_key")));
        }).bounds(0, 0, 120, 20).build();
        Button clearKeyButton = Button.builder(Component.literal("✖"), button -> {
            bind.clearKeyTranslations();
            finishKeyCapture();
        }).bounds(0, 0, 20, 20).build();
        clearKeyButton.setTooltip(Tooltip.create(Component.translatable("anybind.tooltip.clear_key")));
        rows.addKeyInput(keyButton, clearKeyButton, formWidth);
        rows.addHelp(Component.translatable("anybind.help.keys"), formWidth);

        Button actionTypeButton = Button.builder(actionTypeLabel(), button -> changeActionType())
                .bounds(0, 0, formWidth, 20)
                .build();
        rows.addSingleWidget(Component.translatable("anybind.edit.action"), actionTypeButton, formWidth);

        actionEditor = new ActionEditorForm(client, bind, font, rows, formWidth, isScreenActive);
    }

    private void changeActionType() {
        ActionType nextType = nextValue(ActionType.values(), bind.getActionType());
        flush();
        bind.setAction(Action.createDefault(nextType));
        bind.setConfirmed(false);
        rebuildScreen.run();
    }

    private EditBox textField(String value, Component placeholder) {
        EditBox field = new EditBox(font, 0, 0, 100, 20, placeholder);
        field.setMaxLength(NAME_MAX_LENGTH);
        field.setValue(value);
        field.setHint(placeholder);
        return field;
    }

    private void showKeybindIdState() {
        Component problem = keybindIdProblem(keybindIdField.getValue().trim());
        keybindIdField.setTextColor(problem == null ? FIELD_TEXT_COLOR : UiColors.DANGER);
        keybindIdField.setTooltip(problem == null ? null : Tooltip.create(problem));
    }

    private Component keybindIdProblem(String keybindId) {
        if (keybindId.isEmpty()) {
            return null;
        }
        if (!Bind.KEYBIND_ID_PATTERN.matcher(keybindId).matches()) {
            return Component.translatable("anybind.error.keybind_id_format");
        }
        if (BindConfig.get().isKeybindIdTaken(keybindId, bind)) {
            return Component.translatable("anybind.error.keybind_id_taken");
        }
        return null;
    }

    private String keybindComponentJson() {
        String keybindId = keybindIdField.getValue().trim();
        String key = Bind.KEYBIND_PREFIX + (keybindId.isEmpty() ? bind.getId() : keybindId);
        return "{\"keybind\":\"" + key + "\"}";
    }

    private void finishKeyCapture() {
        isCapturingKey = false;
        keyButton.setMessage(keyLabel());
    }

    private void applyModifiers(int glfwModifiers) {
        EnumSet<Modifier> modifiers = bind.getModifiers();
        modifiers.clear();
        for (Modifier modifier : Modifier.values()) {
            if ((glfwModifiers & modifier.bit()) != 0) {
                modifiers.add(modifier);
            }
        }
    }

    private Component actionTypeLabel() {
        return Component.translatable("anybind.edit.action")
                .append(": ")
                .append(Component.translatable(bind.getActionType().translationKey()));
    }

    private Component enabledLabel() {
        return bind.isEnabled()
                ? UiColors.success(Component.translatable("anybind.edit.enabled"))
                : UiColors.faded(Component.translatable("anybind.edit.disabled"));
    }

    private Tooltip enabledTooltip() {
        return Tooltip.create(Component.translatable(bind.isEnabled()
                ? "anybind.tooltip.enabled"
                : "anybind.tooltip.disabled"));
    }

    private Component keyLabel() {
        return bind.isBound()
                ? Component.literal(bind.comboDisplay())
                : UiColors.muted(Component.translatable("anybind.edit.unbound"));
    }

    private static <T> T nextValue(T[] values, T current) {
        for (int index = 0; index < values.length; index++) {
            if (values[index] == current) {
                return values[(index + 1) % values.length];
            }
        }
        return values[0];
    }
}
