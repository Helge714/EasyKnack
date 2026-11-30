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
    final GLList<PluginManager.Entry> plugins=new GLList<>();
    final GLButton toggle=new GLButton(""),delete=new GLButton(AppText.text("plugins.delete"));
    private final GLLabel hint=new GLLabel(AppText.text("plugins.restart")),status=new GLLabel("");
    private final GLScrollPane scroll=new GLScrollPane(plugins);
    private final PluginManager manager;
    private boolean busy,closed;
    PluginSettingsPanel(){this(PluginManager.current());}
    PluginSettingsPanel(PluginManager manager){
        this.manager=manager;for(var c:List.of(hint,scroll,toggle,delete,status))addGL(c);
        plugins.setItemTextProvider(p->p.name()+" — "+p.version()+" ["+AppText.text(p.enabled()?"plugins.enabled":"plugins.disabled")+"] ("+p.id()+")");
        plugins.getSelectionModel().addSelectionListener((m,o,n)->selectionChanged());
        toggle.addActionListener(e->{var p=plugins.getSelectedValue();if(p!=null)change(()->manager.setEnabled(p.id(),!p.enabled()));});
        delete.addActionListener(e->{var p=plugins.getSelectedValue();if(p!=null)confirmDelete(p);});refresh();
    }
    void refresh(){try{var old=plugins.getSelectedValue();var entries=manager.entries();plugins.setItems(entries);if(!entries.isEmpty()){int index=0;for(int i=0;i<entries.size();i++)if(old!=null&&old.id().equals(entries.get(i).id()))index=i;plugins.setSelectedIndex(index);}selectionChanged();}catch(Exception e){status.setText(e.getMessage());}}
    private void selectionChanged(){var p=plugins.getSelectedValue();toggle.setText(AppText.text(p!=null&&p.enabled()?"plugins.disable":"plugins.enable"));toggle.setEnabled(!busy&&p!=null);delete.setEnabled(!busy&&p!=null);}
    private interface Operation{void run()throws Exception;}
    private void change(Operation action){if(busy)return;busy=true;selectionChanged();CompletableFuture.runAsync(()->{try{action.run();}catch(Exception e){throw new java.util.concurrent.CompletionException(e);}}).whenComplete((v,e)->EventQueue.invokeLater(()->{if(closed)return;busy=false;refresh();status.setText(e==null?AppText.text("plugins.restart"):e.getCause().getMessage());}));}
    private void confirmDelete(PluginManager.Entry plugin){
        var ref=new GLDialog[1];var content=new GLContainer(){
            final GLLabel text=new GLLabel(AppText.format("plugins.confirmDelete",plugin.name()));final GLButton yes=new GLButton(AppText.text("plugins.delete")),no=new GLButton(AppText.text("cancel"));
            {for(var c:List.of(text,yes,no))addGL(c);yes.addActionListener(e->{ref[0].close();change(()->manager.remove(plugin.id()));});no.addActionListener(e->ref[0].close());}
            protected void record(GLContext2D c){}protected void resized(float w,float h){text.setBounds(16,12,w-32,52);no.setBounds(w-224,h-44,96,28);yes.setBounds(w-116,h-44,100,28);}
        };ref[0]=new GLDialog(AppText.text("plugins.manage"),content);ref[0].setDecoration(GLDialog.Decoration.THEMED);ref[0].setSize(620,150);ref[0].show(this);
    }
    protected void record(GLContext2D c){}
    protected void resized(float w,float h){hint.setBounds(0,0,w,54);scroll.setBounds(0,62,w,Math.max(1,h-158));toggle.setBounds(0,h-84,180,28);delete.setBounds(192,h-84,150,28);status.setBounds(0,h-44,w,36);}
    public void close(){closed=true;}
}
