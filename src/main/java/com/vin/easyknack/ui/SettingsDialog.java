package com.vin.easyknack.ui;

import com.vin.easyknack.app.ApplicationSettings.AudioRenderMode;

import java.util.*;
import com.vingame.glswing.component.*;
import com.vingame.glswing.ui.*;
import com.vingame.glswing.rendering.GLContext2D;

/** Categorized settings with reversible appearance and shortcut previews. */
final class SettingsDialog {
    static void show(WorkspaceView owner){show(owner,"general");}
    static void show(WorkspaceView owner,String page){
        var ref=new GLDialog[1];
        var panel=new Panel(owner,()->ref[0].close());panel.pages.selectPage(page);
        ref[0]=new GLDialog(AppText.text("settings"),panel);
        ref[0].setDecoration(GLDialog.Decoration.THEMED);ref[0].setSize(920,610);
        ref[0].closedFuture().thenRun(panel::closed);ref[0].show(owner);
    }
    static final class Panel extends GLContainer {
        private final WorkspaceView owner;
        private final Runnable close;
        private final java.util.function.BiFunction<GLParent,Runnable,java.util.concurrent.CompletionStage<Boolean>> finishPlugins;
        private final java.util.Locale oldLocale=ApplicationSettings.locale();
        private final ApplicationTheme oldTheme=ApplicationTheme.current();
        private final double oldCurvature=ApplicationSettings.connectionCurvature();
        private final double oldNodes=oldTheme.theme().values().getFloat("node.cornerRadius",9),oldEditors=oldTheme.theme().sliderStyle().cornerRadius();
        private final Map<String,List<com.vingame.glswing.input.GLKeyBinding>> oldShortcuts;
        private boolean committed,previewing,disposed;
        final PluginSettingsPanel pluginSettings=new PluginSettingsPanel();
        final GLSettingsPane pages=new GLSettingsPane();
        final GLLabel languageLabel=new GLLabel(AppText.text("settings.language")),themeLabel=new GLLabel(AppText.text("settings.theme"));
        final GLComboBox<String> language=new GLComboBox<>(List.of("Deutsch","English"));
        final GLLabel documentationLabel=new GLLabel(AppText.text("help.language"));
        final GLComboBox<DocumentationViewer.Language> documentation=new GLComboBox<>(List.of(DocumentationViewer.Language.values()));
        final List<BundledThemes.Choice> choices=BundledThemes.available();
        final GLComboBox<BundledThemes.Choice> theme=new GLComboBox<>(choices);
        final GLButton save=new GLButton(AppText.text("save")),cancel=new GLButton(AppText.text("cancel"));
        final GLLabel autosaveLabel=new GLLabel(AppText.text("settings.autosave")),retentionLabel=new GLLabel(AppText.text("settings.retention"));
        final GLNumberSpinner interval=new GLNumberSpinner(5,3600,ApplicationSettings.autosaveSeconds()),retention=new GLNumberSpinner(1,365,ApplicationSettings.recoveryDays());
        final GLSlider curvature=GLSlider.fixed(AppText.text("settings.curvature"),0,1,oldCurvature);
        final GLSlider nodeRounding=GLSlider.fixed(AppText.text("settings.nodeRounding"),0,64,oldNodes);
        final GLSlider editorRounding=GLSlider.fixed(AppText.text("settings.editorRounding"),0,64,oldEditors);
        final GLComboBox<Integer> sampleRate=new GLComboBox<>(java.util.stream.Stream.concat(java.util.stream.Stream.of(8000,16000,22050,32000,44100,48000,88200,96000,176400,192000),java.util.stream.Stream.of(com.vin.easyknack.app.ApplicationSettings.audioSampleRate())).distinct().sorted().toList());
        final GLComboBox<AudioRenderMode> renderMode=new GLComboBox<>(List.of(AudioRenderMode.values()));
        final GLSlider outputDb=GLSlider.fixed(AppText.text("settings.outputGain"),-60,0,com.vin.easyknack.app.ApplicationSettings.audioOutputDb());
        final GLComboBox<Boolean> recordingPeak=new GLComboBox<>(List.of(false,true));
        final GLComboBox<Integer> blockFrames=new GLComboBox<>(List.of(32,64,128,256,512,1024,2048));
        final GLLabel message=new GLLabel("");
        final GLShortcutEditor shortcuts;
        Panel(WorkspaceView owner,Runnable close){this(owner,close,owner::finishPluginDeletions);}
        Panel(WorkspaceView owner,Runnable close,java.util.function.BiFunction<GLParent,Runnable,java.util.concurrent.CompletionStage<Boolean>> finishPlugins){
            this.owner=owner;this.close=close;this.finishPlugins=finishPlugins;oldShortcuts=owner.shortcuts.overrides();
            shortcuts=new GLShortcutEditor(owner.shortcuts,()->{owner.applyShortcutBindings();setGLInputMap(owner.getGLInputMap());});
            language.setSelectedItem(oldLocale.getLanguage().equals("de")?"Deutsch":"English");
            documentation.setSelectedItem(DocumentationViewer.Language.read(ApplicationSettings.documentationLanguage()));
            theme.setSelectedItem(choices.stream().filter(c->c.id().equals(ApplicationTheme.normalizeSelection(ApplicationSettings.theme()))).findFirst().orElseGet(()->choices.stream().filter(c->c.resource().equals(ApplicationTheme.DEFAULT_RESOURCE)).findFirst().orElseThrow()));
            interval.setIntegerValuesOnly(true);interval.setUnit("s");retention.setIntegerValuesOnly(true);retention.setUnit(AppText.text("settings.days"));
            curvature.setToolTipText(AppText.text("settings.curvature.hint"));
            nodeRounding.setUnit("px");editorRounding.setUnit("px");
            sampleRate.setSelectedItem(com.vin.easyknack.app.ApplicationSettings.audioSampleRate());blockFrames.setSelectedItem(com.vin.easyknack.app.ApplicationSettings.audioBlockFrames());
            renderMode.setSelectedItem(com.vin.easyknack.app.ApplicationSettings.audioRenderMode());
            renderMode.setItemTextProvider(mode->AppText.text("settings.renderMode."+mode.name()));
            renderMode.setToolTipText(AppText.text("settings.renderMode.help"));
            outputDb.setUnit("dB");
            outputDb.setToolTipText(AppText.text("settings.outputGain.help"));
            recordingPeak.setSelectedItem(com.vin.easyknack.app.ApplicationSettings.limitRecordingPeak());
            recordingPeak.setItemTextProvider(limit->AppText.text(limit?"settings.recordingPeak.limit":"settings.recordingPeak.original"));
            recordingPeak.setToolTipText(AppText.text("settings.recordingPeak.help"));
            sampleRate.setItemTextProvider(v->v+" Hz");blockFrames.setItemTextProvider(v->v+" "+AppText.text("settings.samples"));
            nodeRounding.setToolTipText(AppText.text("settings.rounding.hint"));editorRounding.setToolTipText(AppText.text("settings.rounding.hint"));
            pages.addPage("general",()->AppText.text("settings.general"),new GLContainer(){
                {for(var c:List.of(languageLabel,language,documentationLabel,documentation,autosaveLabel,interval,retentionLabel,retention))addGL(c);}
                protected void record(GLContext2D c){}
                protected void resized(float w,float h){
                    languageLabel.setBounds(0,0,210,28);language.setBounds(220,0,Math.max(1,w-220),28);
                    documentationLabel.setBounds(0,44,210,28);documentation.setBounds(220,44,Math.max(1,w-220),28);
                    autosaveLabel.setBounds(0,100,250,28);interval.setBounds(270,100,Math.max(1,w-270),28);
                    retentionLabel.setBounds(0,144,250,28);retention.setBounds(270,144,Math.max(1,w-270),28);
                }
            });
            pages.addPage("audio-midi",()->AppText.text("settings.audioMidi"),new GLContainer(){
                final GLLabel info=new GLLabel(AppText.text("settings.audioMidi.document")),rateLabel=new GLLabel(AppText.text("settings.sampleRate")),blockLabel=new GLLabel(AppText.text("settings.blockSize")),restartHint=new GLLabel(AppText.text("settings.audioRestart"));
                final GLLabel renderLabel=new GLLabel(AppText.text("settings.renderMode")), recordingLabel=new GLLabel(AppText.text("settings.recordingPeak"));
                final GLButton document=new GLButton(AppText.text("document.settings")),devices=new GLButton(AppText.text("settings.refreshDevices"));
                {for(var c:List.of(info,document,devices,rateLabel,blockLabel,restartHint,sampleRate,blockFrames,renderLabel,renderMode,outputDb,recordingLabel,recordingPeak))addGL(c);document.addActionListener(e->owner.showDocumentSettings());devices.addActionListener(e->owner.refreshDevices());}
                protected void record(GLContext2D c){}
                protected void resized(float w,float h){
                    float field=Math.max(1,w-180);
                    rateLabel.setBounds(0,0,170,28);sampleRate.setBounds(180,0,field,28);
                    blockLabel.setBounds(0,44,170,28);blockFrames.setBounds(180,44,field,28);
                    renderLabel.setBounds(0,88,170,28);renderMode.setBounds(180,88,field,28);
                    outputDb.setBounds(0,132,w,28);
                    recordingLabel.setBounds(0,176,170,28);recordingPeak.setBounds(180,176,field,28);
                    restartHint.setBounds(0,216,w,36);info.setBounds(0,266,w,48);
                    document.setBounds(0,324,w,28);devices.setBounds(0,368,w,28);
                }
            });
            pages.addPage("appearance",()->AppText.text("settings.appearance"),new GLContainer(){
                {for(var c:List.of(themeLabel,theme,curvature,nodeRounding,editorRounding))addGL(c);}
                protected void record(GLContext2D c){}
                protected void resized(float w,float h){
                    themeLabel.setBounds(0,0,130,28);theme.setBounds(140,0,Math.max(1,w-140),28);
                    curvature.setBounds(0,64,w,32);nodeRounding.setBounds(0,112,w,32);editorRounding.setBounds(0,160,w,32);
                }
            });
            pages.addPage("shortcuts",()->AppText.text("settings.shortcuts"),shortcuts);
            pages.addPage("plugins",()->AppText.literal("Plugins"),pluginSettings);
            pluginSettings.install.addActionListener(e->owner.installPlugin(pluginSettings,pluginSettings::refresh));
            pluginSettings.rebuild.addActionListener(e->owner.rebuildPlugins(pluginSettings,pluginSettings::refresh));
            pluginSettings.compiler.addActionListener(e->owner.configurePluginCompiler(pluginSettings));
            for(var c:List.of(pages,save,cancel,message))addGL(c);
            curvature.addChangeListener(e->owner.previewCurvature(curvature.getValue()));
            nodeRounding.addChangeListener(e->previewRounding());editorRounding.addChangeListener(e->previewRounding());
            language.addActionListener(e->preview());theme.addActionListener(e->preview());
            cancel.addActionListener(e->close.run());save.addActionListener(e->save());
        }
        private void refreshDialog(){
            GLParent root=this;while(root instanceof GLContainer c&&c.getGLParent()!=null)root=c.getGLParent();
            root.setGLTheme(ApplicationTheme.current().theme());root.setGLLocalizer(GLLocalizer.forLocale(ApplicationSettings.locale()));
            LiveLanguage.refresh(this);pages.refreshLabels();shortcuts.refreshLabels();retention.setUnit(AppText.text("settings.days"));
            documentation.setItemTextProvider(Object::toString);
        }
        private void previewRounding(){owner.previewRounding(nodeRounding.getValue(),editorRounding.getValue());refreshDialog();}
        private void preview(){
            if(previewing||theme.getSelectedItem()==null)return;previewing=true;
            try{
                owner.previewAppearance(java.util.Locale.forLanguageTag(language.getSelectedItem().equals("Deutsch")?"de":"en"),ApplicationTheme.loadSelection(theme.getSelectedItem().id()));
                refreshDialog();message.setText("");
            }catch(Exception failure){message.setText(failure.getMessage());}finally{previewing=false;}
        }
        private void save(){
            if(pluginSettings.isBusy()){message.setText(AppText.text("plugins.wait"));return;}
            save.setEnabled(false);cancel.setEnabled(false);
            pluginSettings.saveChanges().thenCompose(saved->Boolean.TRUE.equals(saved)?finishPlugins.apply(this,()->{pages.selectPage("plugins");pluginSettings.refresh();}):java.util.concurrent.CompletableFuture.completedFuture(false)).whenComplete((accepted,failure)->java.awt.EventQueue.invokeLater(()->{
                if(disposed)return;save.setEnabled(true);cancel.setEnabled(true);
                if(failure!=null){message.setText(failure.getMessage());return;}
                if(Boolean.TRUE.equals(accepted))persistSettings();
            }));
        }
        private void persistSettings(){
            try{
                shortcuts.cancelPendingEdits();
                var selected=ApplicationTheme.loadSelection(theme.getSelectedItem().id());
                ApplicationSettings.save(language.getSelectedItem().equals("Deutsch")?"de":"en",theme.getSelectedItem().id(),(int)interval.getValue(),(int)retention.getValue(),curvature.getValue());
                ApplicationSettings.saveDocumentationLanguage(documentation.getSelectedItem().id);
                com.vin.easyknack.app.ApplicationSettings.saveCornerRadiiAndShortcuts(nodeRounding.getValue(),editorRounding.getValue(),owner.shortcuts.overrides());
                boolean formatChanged=sampleRate.getSelectedItem()!=com.vin.easyknack.app.ApplicationSettings.audioSampleRate()||blockFrames.getSelectedItem()!=com.vin.easyknack.app.ApplicationSettings.audioBlockFrames();
                com.vin.easyknack.app.ApplicationSettings.saveAudioFormat(sampleRate.getSelectedItem(),blockFrames.getSelectedItem());
                com.vin.easyknack.app.ApplicationSettings.saveAudioRenderMode(renderMode.getSelectedItem());
                com.vin.easyknack.app.ApplicationSettings.saveAudioLevels(outputDb.getValue(),recordingPeak.getSelectedItem());
                if(formatChanged)owner.audioFormatChanged();
                owner.previewAppearance(java.util.Locale.forLanguageTag(language.getSelectedItem().equals("Deutsch")?"de":"en"),selected);
                committed=true;owner.applySettings();close.run();
            }catch(Exception failure){message.setText(failure.getMessage());}
        }
        void closed(){
            disposed=true;pluginSettings.close();
            shortcuts.cancelPendingEdits();
            if(committed)return;
            owner.shortcuts.restore(oldShortcuts);owner.applyShortcutBindings();
            owner.restoreAppearance(oldLocale,oldTheme,oldNodes,oldEditors);
            ApplicationSettings.previewLocale(null);owner.previewCurvature(oldCurvature);
        }
        @Override protected void record(GLContext2D c){}
        @Override protected void resized(float w,float h){
            pages.setBounds(0,0,w,Math.max(1,h-88));message.setBounds(200,h-84,Math.max(1,w-220),32);
            cancel.setBounds(w-230,h-42,100,28);save.setBounds(w-120,h-42,100,28);
        }
    }
}
