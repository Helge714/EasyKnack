package com.vin.easyknack.ui;

import com.vin.easyknack.audio.OscInput;
import com.vingame.glswing.component.GLContainer;
import com.vingame.glswing.ui.GLComboBox;
import com.vingame.glswing.ui.GLTextEditor;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Editable address with a standard combo box for discovered commands. */
final class OscCommandPicker extends GLContainer {
    private record Command(String address, String sender) {}

    final GLTextEditor text = new GLTextEditor();
    private final GLComboBox<Command> commands = new GLComboBox<>();
    private final Supplier<OscInput.Endpoint> endpoint;
    private List<Command> listed = List.of();
    private boolean refreshing;

    OscCommandPicker(Supplier<OscInput.Endpoint> endpoint, Consumer<String> selected) {
        this.endpoint = endpoint;
        addGL(commands);
        addGL(text);
        commands.setToolTipText(AppText.text("driver.osc.choose"));
        commands.setItemTextProvider(item -> item.address().isEmpty()
                ? AppText.text("driver.osc.empty") : item.address() + " · " + item.sender());
        commands.addActionListener(event -> {
            if (refreshing) return;
            var item = commands.getSelectedItem();
            if (item != null && !item.address().isEmpty()) {
                text.setText(item.address());
                selected.accept(item.address());
            }
        });
    }

    void refresh() {
        if (commands.isPopupVisible()) return;
        var current = endpoint.get();
        var discovered = OscMonitor.shared().rows("").stream()
                .filter(row -> row.key.argument() == 0 && row.key.endpoint().equals(current))
                .map(row -> new Command(row.key.address(), row.key.sender()))
                .sorted(java.util.Comparator.comparing(Command::address).thenComparing(Command::sender))
                .toList();
        if (discovered.equals(listed) && !commands.getItems().isEmpty()) return;
        listed = discovered;
        refreshing = true;
        try {
            commands.removeAllItems();
            if (listed.isEmpty()) commands.addItem(new Command("", ""));
            else listed.forEach(commands::addItem);
            commands.setSelectedItem(null);
        } finally {
            refreshing = false;
        }
    }

    @Override protected void resized(float w, float h) {
        commands.setBounds(0, 0, w, h);
        var style = getGLTheme().comboBoxStyle();
        float arrowWidth = style.arrowAreaWidth() + 2 * style.padding().right();
        text.setBounds(0, 0, Math.max(0, w - arrowWidth), h);
    }

    @Override protected void record(com.vingame.glswing.rendering.GLContext2D c) {}
}
