package com.vin.easyknack.ui;

import java.util.List;
import java.util.function.Consumer;
import com.vingame.glswing.component.GLContainer;
import com.vingame.glswing.rendering.GLContext2D;
import com.vingame.glswing.ui.GLButton;
import com.vingame.glswing.ui.GLLabel;
import com.vingame.glswing.ui.GLList;
import com.vingame.glswing.ui.GLScrollPane;

final class ProjectStartPanel extends GLContainer {
    private final GLLabel heading = new GLLabel(AppText.text("recent.title"));
    private final GLLabel empty = new GLLabel(AppText.text("recent.empty"));
    private final GLButton create = new GLButton(AppText.text("new"));
    private final GLButton openFile = new GLButton(AppText.text("open"));
    private final GLButton open = new GLButton(AppText.text("recent.openProject"));
    private final GLButton pin = new GLButton("");
    private final GLButton remove = new GLButton(AppText.text("recent.remove"));
    private final GLList<RecentProjects.Entry> projects = new GLList<>();
    private final GLScrollPane scroll = new GLScrollPane(projects);
    private List<RecentProjects.Entry> entries = List.of();

    ProjectStartPanel(Runnable createProject, Runnable chooseFile, Consumer<RecentProjects.Entry> openProject,
                      Consumer<RecentProjects.Entry> togglePin, Consumer<RecentProjects.Entry> removeProject) {
        for (var widget : List.of(heading, empty, create, openFile, scroll, open, pin, remove)) addGL(widget);
        projects.setItemTextProvider(entry -> (entry.pinned() ? AppText.text("recent.pinnedPrefix") : "")
                + RecentProjects.label(entry, entries));
        projects.getSelectionModel().addSelectionListener((model, before, after) -> updateSelection());
        create.addActionListener(event -> createProject.run());
        openFile.addActionListener(event -> chooseFile.run());
        open.addActionListener(event -> openProject.accept(projects.getSelectedValue()));
        pin.addActionListener(event -> togglePin.accept(projects.getSelectedValue()));
        remove.addActionListener(event -> removeProject.accept(projects.getSelectedValue()));
    }

    void refresh(List<RecentProjects.Entry> projectsToShow) {
        var selected = projects.getSelectedValue();
        entries = projectsToShow;
        projects.setItems(entries);
        if (!entries.isEmpty()) {
            int index = 0;
            if (selected != null) {
                for (int i = 0; i < entries.size(); i++)
                    if (entries.get(i).path().equals(selected.path())) index = i;
            }
            projects.setSelectedIndex(index);
        }
        empty.setVisible(entries.isEmpty());
        scroll.setVisible(!entries.isEmpty());
        open.setVisible(!entries.isEmpty());
        pin.setVisible(!entries.isEmpty());
        remove.setVisible(!entries.isEmpty());
        updateSelection();
    }

    private void updateSelection() {
        var entry = projects.getSelectedValue();
        open.setEnabled(entry != null);
        pin.setEnabled(entry != null);
        remove.setEnabled(entry != null);
        pin.setText(AppText.text(entry != null && entry.pinned() ? "recent.unpin" : "recent.pin"));
        open.setToolTipText(entry == null ? "" : entry.path().toString());
    }

    float preferredHeight() {
        return entries.isEmpty() ? 146 : 116 + Math.min(290, entries.size() * 27) + 60;
    }

    @Override protected void record(GLContext2D context) {
        var theme = getGLTheme();
        var values = theme.values();
        float radius = 10;
        context.fillRoundRect(0, 0, getWidth(), getHeight(), radius,
                values.getColor("palette.surface", theme.buttonStyle().background()));
        context.drawRoundRect(0, 0, getWidth(), getHeight(), radius,
                values.getColor("dialog.border"));
    }

    @Override protected void resized(float width, float height) {
        float margin = 20;
        float content = Math.min(860, Math.max(0, width - margin * 2));
        float left = (width - content) / 2;
        float button = Math.max(0, Math.min(170, (content - 16) / 3));
        create.setBounds(left, 24, button, 30);
        openFile.setBounds(left + button + 8, 24, button, 30);
        heading.setBounds(left, 74, content, 28);
        empty.setBounds(left, 108, content, 28);
        float listHeight = Math.max(0, height - 166);
        scroll.setBounds(left, 108, content, listHeight);
        float actions = 116 + listHeight;
        open.setBounds(left, actions, button, 30);
        pin.setBounds(left + button + 8, actions, button, 30);
        remove.setBounds(left + (button + 8) * 2, actions, button, 30);
    }
}
