package com.vin.easyknack.ui;

import java.util.*;
import com.vingame.glswing.component.*;
import com.vingame.glswing.ui.*;
import com.vingame.glswing.rendering.GLContext2D;

/** Categorized settings with reversible appearance and shortcut previews. */
final class SettingsDialog {
    static void show(WorkspaceView owner){
        var ref=new GLDialog[1];
        var panel=new Panel(owner,()->ref[0].close());
        ref[0]=new GLDialog(AppText.text("settings"),panel);
        ref[0].setDecoration(GLDialog.Decoration.THEMED);ref[0].setSize(920,610);
        ref[0].closedFuture().thenRun(panel::closed);ref[0].show(owner);
    }
    static final class Panel extends GLContainer {
        private final WorkspaceView owner;
        private final Runnable close;
        private final java.util.Locale oldLocale=ApplicationSettings.locale();
        private final ApplicationTheme oldTheme=ApplicationTheme.current();
        private final double oldCurvature=ApplicationSettings.connectionCurvature();
        private final double oldNodes=com.vin.easyknack.app.ApplicationSettings.nodeRounding(),oldEditors=com.vin.easyknack.app.ApplicationSettings.editorRounding();
        private final Map<String,List<com.vingame.glswing.input.GLKeyBinding>> oldShortcuts;
        private boolean committed,previewing;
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
        final GLSlider nodeRounding=GLSlider.fixed(AppText.text("settings.nodeRounding"),0,1,oldNodes);
        final GLSlider editorRounding=GLSlider.fixed(AppText.text("settings.editorRounding"),0,1,oldEditors);
        final GLLabel message=new GLLabel("");
        final GLShortcutEditor shortcuts;
        Panel(WorkspaceView owner,Runnable close){
            this.owner=owner;this.close=close;oldShortcuts=owner.shortcuts.overrides();
            shortcuts=new GLShortcutEditor(owner.shortcuts,()->{owner.applyShortcutBindings();setGLInputMap(owner.getGLInputMap());});
            language.setSelectedItem(oldLocale.getLanguage().equals("de")?"Deutsch":"English");
            documentation.setSelectedItem(DocumentationViewer.Language.read(ApplicationSettings.documentationLanguage()));
            theme.setSelectedItem(choices.stream().filter(c->c.id().equals(ApplicationTheme.normalizeSelection(ApplicationSettings.theme()))).findFirst().orElseGet(()->choices.stream().filter(c->c.resource().equals(ApplicationTheme.DEFAULT_RESOURCE)).findFirst().orElseThrow()));
            interval.setIntegerValuesOnly(true);interval.setUnit("s");retention.setIntegerValuesOnly(true);retention.setUnit(AppText.text("settings.days"));
            curvature.setToolTipText(AppText.text("settings.curvature.hint"));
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
            pages.addPage("appearance",()->AppText.text("settings.appearance"),new GLContainer(){
                {for(var c:List.of(themeLabel,theme,curvature,nodeRounding,editorRounding))addGL(c);}
                protected void record(GLContext2D c){}
                protected void resized(float w,float h){
                    themeLabel.setBounds(0,0,130,28);theme.setBounds(140,0,Math.max(1,w-140),28);
                    curvature.setBounds(0,64,w,32);nodeRounding.setBounds(0,112,w,32);editorRounding.setBounds(0,160,w,32);
                }
            });
            pages.addPage("shortcuts",()->AppText.text("settings.shortcuts"),shortcuts);
            pages.addPage("audio-midi",()->AppText.text("settings.audioMidi"),new GLContainer(){
                final GLLabel info=new GLLabel(AppText.text("settings.audioMidi.document"));
                final GLButton document=new GLButton(AppText.text("document.settings")),devices=new GLButton(AppText.text("settings.refreshDevices"));
                {addGL(info);addGL(document);addGL(devices);document.addActionListener(e->owner.showDocumentSettings());devices.addActionListener(e->owner.refreshDevices());}
                protected void record(GLContext2D c){}
                protected void resized(float w,float h){info.setBounds(0,0,w,56);document.setBounds(0,72,w,28);devices.setBounds(0,120,w,28);}
            });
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
            try{
                var selected=ApplicationTheme.loadSelection(theme.getSelectedItem().id());
                ApplicationSettings.save(language.getSelectedItem().equals("Deutsch")?"de":"en",theme.getSelectedItem().id(),(int)interval.getValue(),(int)retention.getValue(),curvature.getValue());
                ApplicationSettings.saveDocumentationLanguage(documentation.getSelectedItem().id);
                com.vin.easyknack.app.ApplicationSettings.saveAppearanceAndShortcuts(nodeRounding.getValue(),editorRounding.getValue(),owner.shortcuts.overrides());
                owner.previewAppearance(java.util.Locale.forLanguageTag(language.getSelectedItem().equals("Deutsch")?"de":"en"),selected);
                committed=true;owner.applySettings();close.run();
            }catch(Exception failure){message.setText(failure.getMessage());}
        }
        void closed(){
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
