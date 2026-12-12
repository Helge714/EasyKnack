package com.vin.easyknack.ui;

import java.awt.event.WindowEvent;
import javax.swing.JFrame;
import com.vingame.glswing.component.GLContainer;
import com.vingame.glswing.node.GLNodeWorkspace;
import com.vingame.glswing.rendering.GLContext2D;
import com.vingame.glswing.ui.GLLabel;
import com.vingame.glswing.ui.GLMenuBar;
import com.vingame.glswing.ui.GLPopupMenu;

/** All workspace widgets, including the menus, are rendered on the GLCanvas. */
public final class WorkspaceView extends GLContainer implements AutoCloseable, com.vingame.glswing.input.GLKeyTarget, com.vingame.glswing.input.GLKeyPressCaptureTarget, com.vin.easyknack.nodes.AnalysisEditor.Host {
    private javax.swing.Timer launchTimer;
    private JFrame window;
    final com.vingame.glswing.input.GLShortcutRegistry shortcuts=KeyboardShortcuts.create();
    private double displayedNodeRounding=ApplicationTheme.current().theme().values().getFloat("node.cornerRadius",9), displayedEditorRounding=ApplicationTheme.current().theme().sliderStyle().cornerRadius();
    void previewRounding(double nodes,double editors){
        displayedNodeRounding=nodes;displayedEditorRounding=editors;
        ApplicationTheme.activate(ApplicationTheme.current().withCornerRadii(nodes,editors));
        com.vingame.glswing.component.GLParent root=this;
        while(root instanceof GLContainer c && c.getGLParent()!=null)root=c.getGLParent();
        root.setGLTheme(ApplicationTheme.current().theme());
        previewCurvature(displayedCurvature);
    }
    void applyShortcutBindings(){
        var map=shortcuts.inputMap();setGLInputMap(map);
        com.vingame.glswing.component.GLParent root=this;
        while(root instanceof GLContainer c && c.getGLParent()!=null)root=c.getGLParent();
        if(root instanceof com.vingame.glswing.component.GLSwingPanel panel)panel.setGLInputMap(map);
        else if(root instanceof com.vingame.glswing.component.GLSwingContainerCanvas canvas)canvas.setGLInputMap(map);
        if(menuBar!=null)syncMenuBindings(menuBar);
    }
    private void syncMenuBindings(GLContainer container){
        for(var child:container.getGLChildren()){
            if(child instanceof com.vingame.glswing.ui.GLMenuBarItem item){item.getMenu().setGLInputMap(getGLInputMap());}
            syncMenuBindings(child);
        }
    }
    void showDocumentSettings(){DocumentSettings.show(this,controller);}
    void refreshDevices(){controller.refreshAudioEndpoints();}
    void audioFormatChanged(){com.vin.easyknack.audio.AudioProcessing.refresh();}
    private double displayedCurvature=ApplicationSettings.connectionCurvature();
    private boolean openingExternal, examplesStarted;
    private final GLPopupMenu examples = new GLPopupMenu();
    private final BackgroundPreparation backgroundPreparation = new BackgroundPreparation();
    public void acceptLaunches(com.vin.easyknack.DocumentLaunch launches, JFrame window) {
        var pending = new java.util.ArrayDeque<java.nio.file.Path>();
        // Consume the first startup document before showing the default workspace.
        // Later requests still use the normal unsaved-change confirmation.
        try {
            var request = launches.poll();
            if (request != null) pending.addAll(request);
            if (!pending.isEmpty()) {
                documents.openInitial(pending.getFirst());
                pending.removeFirst();
            } else showProjectStart();
        } catch (Exception failure) {
            // Keep failed files queued so the regular open action displays its error.
            failure.printStackTrace();
        }
        launchTimer = new javax.swing.Timer(300, event -> {
            if (!window.isShowing())return;
            if (!examplesStarted) { examplesStarted = true; documents.populateExamples(examples, this::closeAnalysis); backgroundPreparation.start(); }
            documents.checkRecoveryOnStartup();
            if (openingExternal || !documents.canOpenExternal()) return;
            try {
                if (pending.isEmpty()) {
                    var request = launches.poll();
                    if (request == null) return;
                    pending.addAll(request);
                    window.setExtendedState(window.getExtendedState() & ~java.awt.Frame.ICONIFIED);
                    window.toFront(); window.requestFocus();
                }
                if (!pending.isEmpty()) {
                    closeAnalysis(); openingExternal = true;
                    documents.openExternal(pending.removeFirst()).whenComplete((opened, failure) -> openingExternal = false);
                }
            } catch (Exception failure) { failure.printStackTrace(); }
        });
        launchTimer.start();
    }
    private final AnalysisFocusView analysisFocus=new AnalysisFocusView(this::closeAnalysis);
    @Override public void openAnalysis(com.vin.easyknack.nodes.AnalysisEditor.Plot source){
        projectStartOverlay.setVisible(false);
        workspace.setVisible(false);analysisFocus.open(source);resized(getWidth(),getHeight());
    }
    void closeAnalysis(){
        analysisFocus.clear();
        workspace.setVisible(true);
        if(!projectStartOverlay.isVisible())requestGLFocus(workspace.editor());
    }
    com.vingame.glswing.node.GLNode activeNode(){return workspace.editor().getActiveNode();}
    private final GLMenuBar menuBar = new GLMenuBar();
    private final GLLabel heading = new GLLabel(com.vin.easyknack.i18n.AppText.literal("EASYKNACK  /  Audio Graph"));
    private final com.vingame.glswing.ui.GLButton audioLoad = new com.vingame.glswing.ui.GLButton("DSP —");
    private final PluginActivity pluginActivity=new PluginActivity(()->resized(getWidth(),getHeight()));
    private final WorkspaceController controller = new WorkspaceController();
    private final Runnable audioFormatListener=controller::audioFormatChanged;
    private final AudioDiagnosticsPanel diagnostics=new AudioDiagnosticsPanel(()->controller.resetDiagnostics());
    private final GLNodeWorkspace workspace = controller.workspace();
    private final DocumentActions documents;
    private final RecentProjects recentProjects = new RecentProjects();
    private final GLPopupMenu recentMenu = new GLPopupMenu();
    private final ProjectStartPanel projectStart;
    private final GLContainer projectStartOverlay = new GLContainer() {
        @Override protected void record(GLContext2D context) {
            context.fillRect(0, 0, getWidth(), getHeight(), new java.awt.Color(0, 0, 0, 38));
        }
        @Override public void mousePressed(com.vingame.glswing.input.GLMouseEvent event) {
            dismissProjectStart();
            event.consume();
        }
        @Override protected void resized(float width, float height) {
            layoutProjectStart(width, height);
        }
    };
    private final VolumeKeyOverlay volumeOverlay;
    private final GLLabel status = new GLLabel(
            com.vin.easyknack.i18n.AppText.literal("Audio gestoppt · Audio → Start · Parameter im Inspector bearbeiten"));

    public WorkspaceView(JFrame window) {
        this.window=window;
        setName("EasyKnack Workspace");
        applyShortcutBindings();
        status.setVerticalAlignment(GLLabel.VerticalAlignment.CENTER);
        status.setSelectable(true);
        setGLHistoryManager(controller.history());
        controller.enableAudio(status::setText, audioLoad::setText);
        com.vin.easyknack.audio.AudioProcessing.addFormatListener(audioFormatListener);
        volumeOverlay = new VolumeKeyOverlay(window);
        controller.setVolumeKeyListener(volumeOverlay::show);
        controller.setDiagnosticsListener(diagnostics::accept);
        audioLoad.setGLStyle(audioLoad.getGLStyle().withBackground(ApplicationTheme.current().theme().menuBarStyle().background()).withBorder(0,new java.awt.Color(0,0,0,0)));
        audioLoad.setToolTipText(com.vin.easyknack.i18n.AppText.literal("Open render diagnostics"));
        audioLoad.addActionListener(e->toggleDiagnostics());
        documents = new DocumentActions(controller, this, window,pluginActivity::setPhase);
        projectStart = new ProjectStartPanel(documents::newDocument, documents::open, this::openRecent,
                entry -> changeRecent(entry, true), entry -> changeRecent(entry, false));
        projectStartOverlay.setVisible(false);
        projectStartOverlay.addGL(projectStart);
        documents.onDocumentOpened(source -> {
            if(source != null) recentProjects.opened(source);
            projectStartOverlay.setVisible(false);
            closeAnalysis();
            refreshRecentProjects();
        });
        var editor = workspace.editor();
        editor.setName("Audio Nodeeditor");
        editor.setZoomRange(0.25f, 2.5f);
        previewCurvature(ApplicationSettings.connectionCurvature());
        GLPopupMenu file = new GLPopupMenu();
        file.addItem(AppText.text("new"),event->{closeAnalysis();documents.newDocument();}).setShortcutAction("document.new");
        file.addItem(AppText.text("open"), event -> {closeAnalysis();documents.open();}).setShortcutAction("document.open");
        file.addSubMenu(AppText.text("recent.title"), recentMenu);
        refreshRecentProjects();
        file.addItem(AppText.text("save"), event -> documents.save(false)).setShortcutAction("document.save");
        file.addItem(AppText.text("saveAs"), event -> documents.save(true)).setShortcutAction("document.save-as");
        examples.addItem(AppText.text("examples.loading"), event -> documents.populateExamples(examples, this::closeAnalysis));
        file.addSubMenu(AppText.text("examples"),examples);
        file.addSeparator();
        file.addItem(AppText.text("image.export"),event->GraphImageExport.show(controller,this));
        file.addItem(AppText.text("group.import"),event->documents.importGroups());
        file.addSeparator();
        file.addItem(com.vin.easyknack.i18n.AppText.literal("Beenden"), event -> window.dispatchEvent(
                new WindowEvent(window, WindowEvent.WINDOW_CLOSING))).setShortcutAction("app.exit");
        menuBar.addMenu(com.vin.easyknack.i18n.AppText.literal("Datei"), file);

        GLPopupMenu edit = new GLPopupMenu();
        edit.addItem(AppText.text("undo"), event -> controller.history().undo()).setShortcutAction("history.undo");
        edit.addItem(AppText.text("redo"), event -> controller.history().redo()).setShortcutAction("history.redo");
        edit.addSeparator();
        edit.addItem(AppText.text("copy"), event -> { if (controller.actions().canCopy()) controller.actions().copy(); }).setShortcutAction("node.copy");
        edit.addItem(AppText.text("cut"), event -> { if (controller.actions().canCut()) controller.actions().cut(); }).setShortcutAction("node.cut");
        edit.addItem(AppText.text("paste"), event -> controller.paste()).setShortcutAction("node.paste");
        edit.addItem(AppText.text("duplicate"), event -> controller.duplicate()).setShortcutAction("node.duplicate");
        edit.addSeparator();
        edit.addItem(AppText.text("delete"), event -> editor.deleteSelection()).setShortcutAction("node.delete-selection");
        edit.addItem(AppText.text("exclude"), event -> {
            if(controller.actions().canExclude()) controller.actions().exclude();
        }).setShortcutAction("node.exclude-selection");
        edit.addItem(AppText.text("selectAll"), event -> editor.setSelectedNodes(editor.getNodes())).setShortcutAction("node.select-all");
        edit.addItem(com.vin.easyknack.i18n.AppText.literal("Auswahl aufheben"), event -> editor.clearSelection());
        menuBar.addMenu(com.vin.easyknack.i18n.AppText.literal("Bearbeiten"), edit);

        GLPopupMenu nodes = new GLPopupMenu();
        nodes.addItem(AppText.text("addNode"), event -> controller.showNodeCatalog()).setShortcutAction("node.create");
        nodes.addItem(AppText.text("rename"),event->{var node=editor.getActiveNode();if(node!=null&&node.isTitleEditable())node.editTitle();}).setShortcutAction("node.edit-title");
        nodes.addItem(AppText.text("move"),event->{if(!editor.getSelectedNodes().isEmpty()){var point=editor.pointerGraphPosition();editor.beginPlacement(controller.actions().beginMoveSelection(point[0],point[1]));}}).setShortcutAction("node.move-selection");
        nodes.addItem(AppText.text("arrange"), event -> workspace.arrangeAll()).setShortcutAction("node.arrange-all");
        nodes.addSeparator();
        nodes.addItem(AppText.text("ungroup"),event->ungroup()).setShortcutAction("app.ungroup");
        nodes.addItem(AppText.text("hide"), event -> controller.actions().toggleHidden()).setShortcutAction("node.toggle-hidden");
        nodes.addItem(AppText.text("shortcuts.mirror"), event -> controller.actions().toggleMirrored()).setShortcutAction("node.toggle-mirrored");
        nodes.addItem(AppText.text("mute"), event -> controller.actions().toggleMuted()).setShortcutAction("node.toggle-muted");
        nodes.addSeparator();
        nodes.addItem(AppText.text("group.create"), event -> {
            if (controller.actions().canExtractComposite()) controller.actions().extractComposite();
        }).setShortcutAction("node.extract-composite");
        nodes.addItem(AppText.text("group.open"), event -> {
            if (controller.actions().canOpenSelectedComposite()) controller.actions().openSelectedComposite();
        }).setShortcutAction("node.open-composite");
        nodes.addItem(com.vin.easyknack.i18n.AppText.literal("Export group as plugin …"), event -> documents.exportGroup());
        menuBar.addMenu(com.vin.easyknack.i18n.AppText.literal("Nodes"), nodes);
        GLPopupMenu plugins=new GLPopupMenu();
        plugins.addItem(AppText.text("plugins.manage"),event->SettingsDialog.show(this,"plugins"));

        GLPopupMenu audio = new GLPopupMenu();
        var startAudio=audio.addItem(com.vin.easyknack.i18n.AppText.literal("Start"), event -> controller.startAudio());
        var stopAudio=audio.addItem(com.vin.easyknack.i18n.AppText.literal("Stop"), event -> controller.stopAudio());
        startAudio.setShortcutAction("app.audio.start");
        stopAudio.setShortcutAction("app.audio.stop");
        stopAudio.setEnabled(false);
        controller.setAudioStateListener(state->{
            diagnostics.state(state);
            startAudio.setEnabled(state==com.vin.easyknack.audio.AudioHostService.State.STOPPED);
            stopAudio.setEnabled(state==com.vin.easyknack.audio.AudioHostService.State.STARTING
                    || state==com.vin.easyknack.audio.AudioHostService.State.RUNNING
                    || state==com.vin.easyknack.audio.AudioHostService.State.PAUSED);
        });
        audio.addItem(com.vin.easyknack.i18n.AppText.literal("Geräte und Anwendungen aktualisieren"), event -> controller.refreshAudioEndpoints());
        audio.addItem(AudioDiagnosticsPanel.text("title","Render diagnostics"),event->toggleDiagnostics());
        menuBar.addMenu(com.vin.easyknack.i18n.AppText.literal("Audio"), audio);

        GLPopupMenu view = new GLPopupMenu();
        view.addItem(AppText.text("osc.monitor"),event->MidiDrivers.of(controller).osc.show(this,null));
        view.addItem(com.vin.easyknack.i18n.AppText.literal("Vergrößern"), event -> editor.zoomBy(1.2f)).setShortcutAction("app.view.zoom-in");
        view.addItem(com.vin.easyknack.i18n.AppText.literal("Verkleinern"), event -> editor.zoomBy(1 / 1.2f)).setShortcutAction("app.view.zoom-out");
        view.addItem(com.vin.easyknack.i18n.AppText.literal("Ansicht zurücksetzen"), event -> editor.resetView()).setShortcutAction("app.view.reset");
        view.addItem(AppText.text("view.fitAll"), event -> editor.fitAllNodes()).setShortcutAction("app.view.fit");
        view.addItem(AppText.text("inspector"), event -> workspace.setInspectorVisible(!workspace.isInspectorVisible())).setShortcutAction("app.inspector");
        view.addSeparator();
        view.addItem(com.vin.easyknack.i18n.AppText.literal("Zurück"), event -> {if(analysisFocus.isVisible())closeAnalysis();else workspace.navigateBack();}).setShortcutAction("app.view.back");
        view.addItem(com.vin.easyknack.i18n.AppText.literal("Vorwärts"), event -> workspace.navigateForward()).setShortcutAction("app.view.forward");
        menuBar.addMenu(com.vin.easyknack.i18n.AppText.literal("Ansicht"), view);

        var settings=new GLPopupMenu();settings.addItem(AppText.text("settings.preferences"),e->SettingsDialog.show(this)).setShortcutAction(KeyboardShortcuts.SETTINGS);settings.addItem(AppText.text("document.settings"),e->DocumentSettings.show(this,controller));menuBar.addMenu(AppText.text("settings"),settings);
        menuBar.addMenu(com.vin.easyknack.i18n.AppText.literal("Plugins"),plugins);
        menuBar.addMenu(AppText.text("help"), HelpMenu.create(this));
        addGL(workspace);
        addGL(analysisFocus);
        addGL(projectStartOverlay);

        addGL(audioLoad);
        addGL(diagnostics);
        addGL(pluginActivity);
        addGL(status);
        addGL(menuBar);
        applyShortcutBindings();
    }

    private void showProjectStart() {
        refreshRecentProjects();
        projectStartOverlay.setVisible(true);
    }

    private void dismissProjectStart() {
        projectStartOverlay.setVisible(false);
        requestGLFocus(workspace.editor());
    }

    private void layoutProjectStart(float width, float height) {
        if (projectStart == null) return;
        float panelWidth = Math.min(700, Math.max(0, width - 32));
        float panelHeight = Math.min(projectStart.preferredHeight(), Math.max(0, height - 24));
        projectStart.setBounds((width - panelWidth) / 2, (height - panelHeight) / 2, panelWidth, panelHeight);
    }

    private void refreshRecentProjects() {
        var entries = recentProjects.entries();
        projectStart.refresh(entries);
        layoutProjectStart(projectStartOverlay.getWidth(), projectStartOverlay.getHeight());
        recentMenu.removeAllItems();
        if (entries.isEmpty()) recentMenu.addItem(AppText.text("recent.empty"), event -> {}).setEnabled(false);
        for (var entry : entries) {
            String label = (entry.pinned() ? AppText.text("recent.pinnedPrefix") : "") + RecentProjects.label(entry, entries);
            recentMenu.addItem(label, event -> openRecent(entry)).setToolTipText(entry.path().toString());
        }
        if (!entries.isEmpty()) {
            recentMenu.addSeparator();
            var manage = new GLPopupMenu();
            for (var entry : entries) {
                var actions = new GLPopupMenu();
                actions.addItem(AppText.text(entry.pinned() ? "recent.unpin" : "recent.pin"), event -> changeRecent(entry, true));
                actions.addItem(AppText.text("recent.remove"), event -> changeRecent(entry, false));
                manage.addSubMenu(RecentProjects.label(entry, entries), actions);
            }
            recentMenu.addSubMenu(AppText.text("recent.manage"), manage);
        }
    }

    private void openRecent(RecentProjects.Entry entry) {
        if (entry == null) return;
        closeAnalysis();
        documents.openExternal(entry.path());
    }

    private void changeRecent(RecentProjects.Entry entry, boolean pin) {
        if (entry == null) return;
        if (pin) recentProjects.togglePin(entry.path());
        else recentProjects.remove(entry.path());
        refreshRecentProjects();
    }

    void previewCurvature(double value){displayedCurvature=value;ConnectionAppearance.apply(workspace.editor(),value);}
    @Override protected void themeChanged(){super.themeChanged();if(workspace!=null)ConnectionAppearance.apply(workspace.editor(),displayedCurvature);}
    void previewAppearance(java.util.Locale locale,ApplicationTheme theme){
        ApplicationSettings.previewLocale(locale);ApplicationTheme.activate(theme.withCornerRadii(displayedNodeRounding,displayedEditorRounding));refreshAppearance();
    }
    void restoreAppearance(java.util.Locale locale,ApplicationTheme theme,double nodes,double editors){
        displayedNodeRounding=nodes;displayedEditorRounding=editors;
        ApplicationSettings.previewLocale(locale);ApplicationTheme.activate(theme);refreshAppearance();
    }
    void applySettings(){
        ApplicationSettings.previewLocale(null);refreshAppearance();
        previewCurvature(ApplicationSettings.connectionCurvature());documents.applyRecoverySettings();applyShortcutBindings();
    }
    private void refreshAppearance(){
        AppText.reload();com.vin.easyknack.nodes.NodeText.reload();
        com.vingame.glswing.component.GLParent root=this;
        while(root instanceof com.vingame.glswing.component.GLContainer c && c.getGLParent()!=null)root=c.getGLParent();
        root.setGLTheme(ApplicationTheme.current().theme());
        root.setGLLocalizer(com.vingame.glswing.ui.GLLocalizer.forLocale(ApplicationSettings.locale()));
        controller.refreshAppearance();
        previewCurvature(displayedCurvature);
        LiveLanguage.refresh(this);
        refreshRecentProjects();
        audioLoad.setGLStyle(audioLoad.getGLStyle().withBackground(ApplicationTheme.current().theme().menuBarStyle().background()).withBorder(0,new java.awt.Color(0,0,0,0)));
        resized(getWidth(),getHeight());
    }
    @Override protected void record(GLContext2D context) { context.fillRect(0,Math.max(34,getHeight()-32),getWidth(),32,ApplicationTheme.current().theme().menuBarStyle().background()); }
    private void toggleDiagnostics(){diagnostics.setVisible(!diagnostics.isVisible());resized(getWidth(),getHeight());}

    @Override protected void resized(float width, float height) {
        menuBar.setBounds(0, 0, width, 34);
        float bottom=Math.max(34,height-32);
        float diagnosticHeight=diagnostics.isVisible()?Math.min(300,Math.max(200,height*.45f)):0;
        diagnostics.setBounds(0,bottom-diagnosticHeight,width,diagnosticHeight);
        workspace.setBounds(0,34,width,Math.max(0,bottom-34-diagnosticHeight));
        analysisFocus.setBounds(0,34,width,Math.max(0,bottom-34-diagnosticHeight));
        if (projectStartOverlay != null) projectStartOverlay.setBounds(0,34,width,Math.max(0,bottom-34-diagnosticHeight));
        float loadWidth=Math.min(460,width*.48f);
        audioLoad.setBounds(width-loadWidth-8,bottom,loadWidth,28);
        status.setBounds(12,bottom,Math.max(0,width-loadWidth-28),32);
        pluginActivity.setBounds(12,bottom,Math.max(0,width-loadWidth-28),28);
        status.setVisible(!pluginActivity.isVisible());
        if (documents != null && width > 0 && height > 0) documents.initializeViewCheckpoint();
    }

    private void ungroup(){
        try{controller.ungroupSelection();}catch(IllegalArgumentException failure){status.setText(failure.getMessage());}
    }

    @Override public boolean capturesKeyPress(com.vingame.glswing.input.GLKeyEvent event){
        return !analysisFocus.isVisible() && getGLInputMap().matches(KeyboardShortcuts.INSPECTOR,event);
    }
    @Override public void keyPressed(com.vingame.glswing.input.GLKeyEvent event) {
        if(event.isConsumed())return;
        var map=getGLInputMap();
        if(analysisFocus.isVisible() && map.matches(com.vingame.glswing.input.GLInputActions.CANCEL,event)){closeAnalysis();event.consume();return;}
        if(map.matches("document.save",event)){documents.save(false);}
        else if(map.matches("document.save-as",event)){documents.save(true);}
        else if(map.matches("document.new",event)){closeAnalysis();documents.newDocument();}
        else if(map.matches("document.open",event)){closeAnalysis();documents.open();}
        else if(map.matches(KeyboardShortcuts.START,event)){controller.startAudio();}
        else if(map.matches(KeyboardShortcuts.STOP,event)){controller.stopAudio();}
        else if(map.matches(KeyboardShortcuts.SETTINGS,event)){SettingsDialog.show(this);}
        else if(map.matches(KeyboardShortcuts.EXIT,event)){if(window!=null)window.dispatchEvent(new WindowEvent(window,WindowEvent.WINDOW_CLOSING));}
        else if(map.matches(KeyboardShortcuts.BACK,event)){if(analysisFocus.isVisible())closeAnalysis();else workspace.navigateBack();}
        else if(map.matches(KeyboardShortcuts.FORWARD,event)){workspace.navigateForward();}
        else if(!analysisFocus.isVisible()){
            if(map.matches(KeyboardShortcuts.FIT,event)){workspace.editor().fitAllNodes();}
            else if(map.matches(KeyboardShortcuts.UNGROUP,event)){ungroup();}
            else if(map.matches(KeyboardShortcuts.INSPECTOR,event)){workspace.setInspectorVisible(!workspace.isInspectorVisible());}
            else if(map.matches(KeyboardShortcuts.DOCUMENTATION,event)){NodeDocumentation.openActive(this,activeNode());}
            else if(map.matches(KeyboardShortcuts.ZOOM_IN,event)){workspace.editor().zoomBy(1.2f);}
            else if(map.matches(KeyboardShortcuts.ZOOM_OUT,event)){workspace.editor().zoomBy(1/1.2f);}
            else if(map.matches(KeyboardShortcuts.RESET_VIEW,event)){workspace.editor().resetView();}
            else {workspace.editor().keyPressed(event);return;}
        }else return;
        event.consume();
    }

    @Override protected void attached(com.vingame.glswing.component.GLParent parent) {
        super.attached(parent);
        applyShortcutBindings();
        var keyboard=parent.getGLKeyboardManager();
        if(keyboard!=null)keyboard.setDefaultTarget(this);
    }
    @Override protected void detached(com.vingame.glswing.component.GLParent parent) {
        var keyboard=parent.getGLKeyboardManager();
        if(keyboard!=null && keyboard.getDefaultTarget()==this)keyboard.setDefaultTarget(null);
        super.detached(parent);
    }
    @Override public boolean isFocusTraversable() { return false; }
    @Override public boolean preservesKeyboardFocusOnPress(){return analysisFocus.isVisible();}

    public java.util.concurrent.CompletionStage<Boolean> requestClose() { return documents.requestClose(); }
    @Override public void close() { com.vin.easyknack.audio.AudioProcessing.removeFormatListener(audioFormatListener);backgroundPreparation.close(); if (launchTimer != null) launchTimer.stop(); volumeOverlay.close(); com.vin.easyknack.audio.FileAudition.stop(); documents.close(); pluginActivity.close(); controller.close(); }
    java.util.concurrent.CompletionStage<Boolean> finishPluginDeletions(com.vingame.glswing.component.GLParent parent,Runnable cancelled){return documents.finishPluginDeletions(parent,cancelled);}
    void installPlugin(com.vingame.glswing.component.GLParent parent,Runnable changed){documents.importPlugin(parent,changed);}
    void rebuildPlugins(com.vingame.glswing.component.GLParent parent,Runnable changed){documents.rebuildPlugins(parent,changed);}
    void configurePluginCompiler(com.vingame.glswing.component.GLParent parent){documents.configurePluginCompiler(parent);}

}
