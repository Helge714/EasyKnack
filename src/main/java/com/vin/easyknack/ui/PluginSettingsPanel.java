package com.vin.easyknack.ui;

import java.util.*;
import java.awt.EventQueue;
import java.util.concurrent.CompletableFuture;
import com.vin.easyknack.plugins.PluginManager;
import com.vingame.glswing.component.*;
import com.vingame.glswing.ui.*;
import com.vingame.glswing.rendering.GLContext2D;

/** Selectable inventory with reversible deletion marks, finalized by saving Settings. */
final class PluginSettingsPanel extends GLContainer implements AutoCloseable {
    private static final com.vingame.glswing.rendering.GLIcon TRASH=com.vingame.glswing.rendering.GLIcon.fromSvgResource("/easyknack/icons/trash.svg",com.vingame.glswing.rendering.GLIcon.Format.RGBA);
    private static final com.vingame.glswing.rendering.GLIcon STOP=com.vingame.glswing.rendering.GLIcon.fromSvgResource("/easyknack/icons/stop.svg",com.vingame.glswing.rendering.GLIcon.Format.RGBA);
    private static final com.vingame.glswing.rendering.GLIcon RESTORE=com.vingame.glswing.rendering.GLIcon.fromSvgResource("/easyknack/icons/restore.svg",com.vingame.glswing.rendering.GLIcon.Format.RGBA);
    final List<Row> rows=new ArrayList<>();
    final GLButton install=new GLButton(AppText.literal("Install source plugin …")),rebuild=new GLButton(AppText.literal("Rebuild plugins")),compiler=new GLButton(AppText.literal("Configure C++ compiler …"));
    private final GLLabel status=new GLLabel("");
    final GLButton advanced=new GLButton(AppText.text("plugins.advanced"));
    private final Rows list=new Rows();
    private final class Rows extends GLContainer {
        protected void record(GLContext2D c){}
        protected void resized(float w,float h){layoutRows();}
        void layoutRows(){for(int i=0;i<rows.size();i++)rows.get(i).setBounds(0,i*rowHeight(),getWidth(),rowHeight());if(installationRow!=null)installationRow.setBounds(0,rows.size()*rowHeight(),getWidth(),rowHeight());}
    }
    private final GLScrollPane scroll=new GLScrollPane(list);
    private final PluginManager manager;
    private boolean busy,closed,advancedExpanded;
    private final Map<String,Boolean> enabledDraft=new HashMap<>(),deletionDraft=new HashMap<>();
    private String selectedId;
    Row installationRow;
    private java.util.function.BooleanSupplier cancelInstallation=()->false;
    private long installationStarted;
    private final javax.swing.Timer animation=new javax.swing.Timer(40,e->{if(installationRow!=null){installationRow.invalidateRecording();installationRow.repaintGL();}});
    boolean isClosed(){return closed;}
    boolean isBusy(){return busy;}
    void beginInstallation(String name,java.util.function.BooleanSupplier cancel){
        if(closed)return;busy=true;cancelInstallation=cancel;installationStarted=System.nanoTime();
        installationRow=new Row(new PluginManager.Entry("installing","",name,false),true);list.addGL(installationRow);updateListGeometry();updateEnabled();animation.start();
    }
    void installationProgress(String phase){if(!closed&&installationRow!=null)installationRow.label.setText(installationRow.entry.name()+" — "+phase);}
    void finishInstallation(String message){
        animation.stop();if(closed)return;
        if(installationRow!=null){list.removeGL(installationRow);installationRow=null;}busy=false;refresh();status.setText(message);
    }
    private void updateListGeometry(){float height=Math.max(1,(rows.size()+(installationRow==null?0:1))*rowHeight());list.setPreferredGLSize(0,height);list.setSize(list.getWidth(),height);list.layoutRows();}

    Optional<PluginManager.Entry> selectedPlugin(){return rows.stream().map(r->r.entry).filter(e->e.id().equals(selectedId)).findFirst();}
    private float rowHeight(){return Math.max(32,actionSize()+8);}
    private float glyphSize(){return Math.min(18,getGLTheme().checkBoxStyle().boxSize());}
    private float actionSize(){return Math.max(24,glyphSize()+10);}
    private void select(Row row){if(row.pending)return;selectedId=row.entry.id();rows.forEach(Row::selectionChanged);}

    PluginSettingsPanel(){this(PluginManager.current());}
    PluginSettingsPanel(PluginManager manager){
        this.manager=manager;for(var c:List.of(scroll,install,advanced,rebuild,compiler,status))addGL(c);
        rebuild.setVisible(false);compiler.setVisible(false);
        advanced.setIcon(com.vingame.glswing.rendering.GLBuiltinIcons.MOVE_DOWN.icon());
        advanced.addActionListener(e->{
            advancedExpanded=!advancedExpanded;rebuild.setVisible(advancedExpanded);compiler.setVisible(advancedExpanded);
            advanced.setIcon((advancedExpanded?com.vingame.glswing.rendering.GLBuiltinIcons.MOVE_UP:com.vingame.glswing.rendering.GLBuiltinIcons.MOVE_DOWN).icon());
            resized(getWidth(),getHeight());repaintGL();
        });
        scroll.setContentTracksViewportWidth(true);refresh();
    }
    final class Row extends GLControl {
        final PluginManager.Entry entry;
        final boolean pending;
        final GLCheckBox enabled;
        final GLButton delete=new GLButton("");
        final GLLabel label;
        Row(PluginManager.Entry entry){this(entry,false);}
        Row(PluginManager.Entry entry,boolean pending){
            this.entry=entry;this.pending=pending;label=new GLLabel(pending?entry.name():entry.name()+" — "+entry.version()+" ("+entry.id()+")"+(entry.pendingDeletion()?" — "+AppText.text("plugins.pendingDeletion"):""));
            label.setVerticalAlignment(GLLabel.VerticalAlignment.CENTER);setName(entry.name());
            enabled=new GLCheckBox("",entry.enabled());enabled.setHistoryEnabled(false);
            enabled.setName(entry.name()+": "+AppText.text("plugins.enabled"));
            enabled.setToolTipText(AppText.text(entry.enabled()?"plugins.disable":"plugins.enable"));
            enabled.setVisible(!pending);delete.setIcon(pending?STOP:entry.pendingDeletion()?RESTORE:TRASH);
            delete.setToolTipText(AppText.text(pending?"plugins.cancelInstall":entry.pendingDeletion()?"plugins.undoDeletion":"plugins.delete"));delete.setName(AppText.text(pending?"plugins.cancelInstall":entry.pendingDeletion()?"plugins.undoDeletion":"plugins.delete")+": "+entry.name());
            for(var c:List.of(label,enabled,delete))addGL(c);
            enabled.addActionListener(e->{enabledDraft.put(entry.id(),enabled.isSelected());refresh();});
            delete.addActionListener(e->{if(pending){delete.setEnabled(false);boolean accepted=cancelInstallation.getAsBoolean();installationProgress(AppText.text(accepted?"plugins.cancelling":"plugins.finishing"));}else {deletionDraft.put(entry.id(),!entry.pendingDeletion());refresh();}});
            styleActions();
        }
        private void styleActions(){
            if(enabled==null)return;
            float size=actionSize(),glyph=glyphSize(),padding=(size-glyph)/2;
            var theme=getGLTheme();var transparent=new java.awt.Color(0,0,0,0);
            delete.setGLStyle(theme.buttonStyle().withBackground(transparent).withDisabledBackground(transparent)
                .withBorder(0,theme.buttonStyle().borderColor()).withPadding(com.vingame.glswing.layout.GLInsets.all(padding)));
            var check=theme.checkBoxStyle();float contentHeight=Math.max(glyph,getGLFont(check.font()).getLineHeight());
            enabled.setGLStyle(check.withBoxSize(glyph).withPadding(new com.vingame.glswing.layout.GLInsets(Math.max(0,(size-contentHeight)/2),padding,0,padding)));
        }
        private void selectionChanged(){if(label==null)return;var style=GLListStyle.fromTheme(getGLTheme());label.setGLStyle(getGLTheme().labelStyle().withTextColor(entry.pendingDeletion()||!entry.enabled()?style.disabledTextColor():entry.id().equals(selectedId)?style.selectedTextColor():style.textColor()));invalidateRecording();repaintGL();}
        @Override protected void themeChangedAfterChildren(){styleActions();selectionChanged();resized(getWidth(),getHeight());invalidateRecording();}
        @Override protected void controlStateChanged(GLControlState before,GLControlState after){invalidateRecording();}
        @Override protected void controlMousePressed(com.vingame.glswing.input.GLMouseEvent event){
            if(event.getButton()==java.awt.event.MouseEvent.BUTTON1){select(this);event.consume();}
        }
        @Override protected void controlKeyPressed(com.vingame.glswing.input.GLKeyEvent event){
            int key=event.getKeyCode();
            if(key==java.awt.event.KeyEvent.VK_ENTER||key==java.awt.event.KeyEvent.VK_SPACE){select(this);event.consume();}
            else if(key==java.awt.event.KeyEvent.VK_UP||key==java.awt.event.KeyEvent.VK_DOWN){
                int index=Math.max(0,Math.min(rows.size()-1,rows.indexOf(this)+(key==java.awt.event.KeyEvent.VK_UP?-1:1)));
                var next=rows.get(index);select(next);requestGLFocus(next);scroll.scrollRectToVisible(0,index*rowHeight(),next.getWidth(),rowHeight());event.consume();
            }
        }
        protected void record(GLContext2D c){
            var style=GLListStyle.fromTheme(getGLTheme());
            var color=entry.id().equals(selectedId)?style.selectionBackground():getControlState()==GLControlState.HOVERED?style.rowHoverBackground():style.rowBackground();
            c.fillUIRoundRect(0,0,getWidth(),getHeight(),0,color);
            if(pending){
                double phase=((System.nanoTime()-installationStarted)/2_000_000_000.0)%1;
                var accent=style.selectionBackground();var tint=new java.awt.Color(accent.getRed(),accent.getGreen(),accent.getBlue(),90);
                c.beginClip(0,0,getWidth(),getHeight());c.fillUIRoundRect((float)((phase*1.35-.35)*getWidth()),0,getWidth()*.35f,getHeight(),0,tint);c.endClip();
            }
            c.addUIHitArea(0,0,getWidth(),getHeight());
        }
        protected void resized(float w,float h){float side=actionSize(),y=(h-side)/2;label.setBounds(8,0,Math.max(1,w-2*side-24),h);enabled.setBounds(w-2*side-8,y,side,side);delete.setBounds(w-side-4,y,side,side);}

    }
    void refresh(){if(closed)return;try{
        list.removeAllGL();rows.clear();for(var stored:manager.entries()){var entry=new PluginManager.Entry(stored.id(),stored.version(),stored.name(),enabledDraft.getOrDefault(stored.id(),stored.enabled()),deletionDraft.getOrDefault(stored.id(),stored.pendingDeletion()));var row=new Row(entry);rows.add(row);list.addGL(row);}
        if(selectedPlugin().isEmpty())selectedId=rows.isEmpty()?null:rows.get(0).entry.id();
        if(installationRow!=null)list.addGL(installationRow);updateListGeometry();
        rows.forEach(Row::selectionChanged);updateEnabled();repaintGL();
    }catch(Exception e){status.setText(e.getMessage());}}
    private void updateEnabled(){for(var row:rows){row.enabled.setEnabled(!busy&&!row.entry.pendingDeletion());row.delete.setEnabled(!busy);}install.setEnabled(!busy);advanced.setEnabled(!busy);rebuild.setEnabled(!busy);compiler.setEnabled(!busy);}
    java.util.concurrent.CompletionStage<Boolean> saveChanges(){
        if(busy||closed)return CompletableFuture.completedFuture(false);
        if(enabledDraft.isEmpty()&&deletionDraft.isEmpty())return CompletableFuture.completedFuture(true);
        busy=true;updateEnabled();WorkspaceController.rememberPluginContracts();var result=new CompletableFuture<Boolean>();
        var enabled=Map.copyOf(enabledDraft);var deletions=Map.copyOf(deletionDraft);
        CompletableFuture.supplyAsync(()->{try{return manager.saveSettings(enabled,deletions,p->EventQueue.invokeLater(()->{if(!closed)status.setText(p);}));}catch(Exception e){throw new java.util.concurrent.CompletionException(e);}})
            .whenComplete((prepared,failure)->EventQueue.invokeLater(()->{
                Throwable problem=failure;
                try{if(problem==null){manager.applyEnabled(prepared);WorkspaceController.refreshPluginAvailability();enabledDraft.clear();deletionDraft.clear();}}
                catch(RuntimeException e){problem=e;}
                finally{busy=false;if(!closed){refresh();status.setText(problem==null?"":problem.getCause()==null?problem.getMessage():problem.getCause().getMessage());}result.complete(problem==null);}
            }));return result;
    }
    protected void record(GLContext2D c){}
    protected void resized(float w,float h){
        float header=h-80-(advancedExpanded?72:0);
        scroll.setBounds(0,0,w,Math.max(1,header-46));install.setBounds(0,header-36,w,28);
        advanced.setBounds(0,header,w,28);
        rebuild.setBounds(16,header+36,Math.max(1,w-16),28);compiler.setBounds(16,header+72,Math.max(1,w-16),28);
        status.setBounds(0,h-44,w,36);
    }
    public void close(){closed=true;animation.stop();}
}
