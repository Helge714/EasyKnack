package com.vin.easyknack.ui;

import java.util.*;
import java.awt.EventQueue;
import java.util.concurrent.CompletableFuture;
import com.vin.easyknack.plugins.PluginManager;
import com.vingame.glswing.component.*;
import com.vingame.glswing.ui.*;
import com.vingame.glswing.rendering.GLContext2D;

/** Explicit persistent operations; loaded definitions are retained until restart. */
final class PluginSettingsPanel extends GLContainer implements AutoCloseable {
    private static final com.vingame.glswing.rendering.GLIcon TRASH=com.vingame.glswing.rendering.GLIcon.fromSvgResource("/easyknack/icons/trash.svg",com.vingame.glswing.rendering.GLIcon.Format.RGBA);
    final List<Row> rows=new ArrayList<>();
    final GLButton install=new GLButton(AppText.literal("Install source plugin …")),rebuild=new GLButton(AppText.literal("Rebuild plugins")),compiler=new GLButton(AppText.literal("Configure C++ compiler …"));
    private final GLLabel hint=new GLLabel(AppText.text("plugins.restart")),status=new GLLabel("");
    private final GLContainer list=new GLContainer(){
        protected void record(GLContext2D c){}
        protected void resized(float w,float h){for(int i=0;i<rows.size();i++)rows.get(i).setBounds(0,i*52,w,48);}
    };
    private final GLScrollPane scroll=new GLScrollPane(list);
    private final PluginManager manager;
    private boolean busy,closed;
    PluginSettingsPanel(){this(PluginManager.current());}
    PluginSettingsPanel(PluginManager manager){
        this.manager=manager;for(var c:List.of(hint,scroll,install,rebuild,compiler,status))addGL(c);
        scroll.setContentTracksViewportWidth(true);refresh();
    }
    final class Row extends GLContainer {
        final PluginManager.Entry entry;
        final GLCheckBox enabled;
        final GLButton delete=new GLButton("");
        final GLLabel label;
        Row(PluginManager.Entry entry){
            this.entry=entry;label=new GLLabel(entry.name()+" — "+entry.version()+" ("+entry.id()+")");
            enabled=new GLCheckBox("",entry.enabled());enabled.setHistoryEnabled(false);
            enabled.setName(entry.name()+": "+AppText.text("plugins.enabled"));
            enabled.setToolTipText(AppText.text(entry.enabled()?"plugins.disable":"plugins.enable"));
            delete.setIcon(TRASH);
            delete.setToolTipText(AppText.text("plugins.delete"));delete.setName(AppText.text("plugins.delete")+": "+entry.name());
            for(var c:List.of(label,enabled,delete))addGL(c);
            enabled.addActionListener(e->{boolean selected=enabled.isSelected();change(()->manager.setEnabled(entry.id(),selected));});
            delete.addActionListener(e->confirmDelete(entry));
        }
        protected void record(GLContext2D c){}
        protected void resized(float w,float h){label.setBounds(4,4,Math.max(1,w-88),40);enabled.setBounds(w-76,10,28,28);delete.setBounds(w-38,10,28,28);}
    }
    void refresh(){if(closed)return;try{
        list.removeAllGL();rows.clear();for(var entry:manager.entries()){var row=new Row(entry);rows.add(row);list.addGL(row);}
        list.setPreferredGLSize(0,Math.max(1,rows.size()*52));list.setSize(list.getWidth(),Math.max(1,rows.size()*52));
        updateEnabled();repaintGL();
    }catch(Exception e){status.setText(e.getMessage());}}
    private void updateEnabled(){for(var row:rows){row.enabled.setEnabled(!busy);row.delete.setEnabled(!busy);}install.setEnabled(!busy);rebuild.setEnabled(!busy);compiler.setEnabled(!busy);}
    private interface Operation{void run()throws Exception;}
    private void change(Operation action){if(busy)return;busy=true;updateEnabled();CompletableFuture.runAsync(()->{try{action.run();}catch(Exception e){throw new java.util.concurrent.CompletionException(e);}}).whenComplete((v,e)->EventQueue.invokeLater(()->{if(closed)return;busy=false;refresh();status.setText(e==null?AppText.text("plugins.restart"):e.getCause().getMessage());}));}
    private void confirmDelete(PluginManager.Entry plugin){
        var ref=new GLDialog[1];var content=new GLContainer(){
            final GLLabel text=new GLLabel(AppText.format("plugins.confirmDelete",plugin.name()));final GLButton yes=new GLButton(AppText.text("plugins.delete")),no=new GLButton(AppText.text("cancel"));
            {for(var c:List.of(text,yes,no))addGL(c);yes.addActionListener(e->{ref[0].close();change(()->manager.remove(plugin.id()));});no.addActionListener(e->ref[0].close());}
            protected void record(GLContext2D c){}protected void resized(float w,float h){text.setBounds(16,12,w-32,52);no.setBounds(w-224,h-44,96,28);yes.setBounds(w-116,h-44,100,28);}
        };ref[0]=new GLDialog(AppText.text("plugins.manage"),content);ref[0].setDecoration(GLDialog.Decoration.THEMED);ref[0].setSize(620,150);ref[0].show(this);
    }
    protected void record(GLContext2D c){}
    protected void resized(float w,float h){hint.setBounds(0,0,w,54);scroll.setBounds(0,62,w,Math.max(1,h-190));install.setBounds(0,h-118,w,28);rebuild.setBounds(0,h-82,Math.max(1,(w-12)/2),28);compiler.setBounds((w+12)/2,h-82,Math.max(1,(w-12)/2),28);status.setBounds(0,h-44,w,36);}
    public void close(){closed=true;}
}
