package com.vin.easyknack.ui;
import java.util.*;
import com.vin.easyknack.formula.*;
import com.vin.easyknack.nodes.NodeState;
import com.vingame.glswing.component.GLContainer;
import com.vingame.glswing.history.GLHistoryManager;
import com.vingame.glswing.node.composite.GLCompositeGraphRegistry;
import com.vingame.glswing.node.document.GLNodeGraphAsset;
import com.vingame.glswing.node.model.GLNodeValue;
import com.vingame.glswing.ui.*;

final class FormulaEditorPanel extends GLContainer implements AutoCloseable {
    private final String assetId;private final GLCompositeGraphRegistry groups;private final GLHistoryManager history;private final FormulaRuntime runtime;private final Runnable changed;
    GLCodeEditor code;
    private final GLButton apply=new GLButton(AppText.text("formula.apply")),format=new GLButton(AppText.text("formula.format"));
    private final GLCheckBox live=new GLCheckBox(AppText.text("formula.live"));
    private final GLComboBox<String> language=new GLComboBox<>(List.of("Formula","C++"));
    private FormulaLiveSession cppSession;
    private boolean cppBuilding;
    private FormulaClangd clangd;
    private boolean clangdRequested;
    private String clangdStatus="";
    private boolean cppMode(){return "C++".equals(language.getSelectedItem());}
    private final NodeTooltipLabel status=new NodeTooltipLabel(""),ports=new NodeTooltipLabel("");
    private final javax.swing.Timer debounce=new javax.swing.Timer(350,e->apply());
    private final GLCheckBox showConsole=new GLCheckBox("Console");
    private final GLCheckBox pauseConsole=new GLCheckBox(AppText.text("formula.pauseConsole"));
    private final GLTextArea console=new GLTextArea();
    private long consoleRevision=-1;
    private final javax.swing.Timer consoleTimer=new javax.swing.Timer(100,e->refreshConsole());
    private boolean closed;

    private void refreshConsole(){
        var revision=com.vin.easyknack.audio.FormulaConsole.revision();
        if(revision==consoleRevision)return;
        consoleRevision=revision;
        console.setText(com.vin.easyknack.audio.FormulaConsole.text());
        console.setCaretPosition(console.getText().length());
    }

    private void updateConsoleTimer(){
        if(showConsole.isSelected()&&!pauseConsole.isSelected()){
            refreshConsole();
            consoleTimer.start();
        }else consoleTimer.stop();
    }
    private boolean updating;private Object schema;private String error="";
    FormulaEditorPanel(String id,GLCompositeGraphRegistry groups,GLHistoryManager history,FormulaRuntime runtime,Runnable changed){
        this(id,groups,history,runtime,changed,BackgroundPreparation.formulaReady());
    }
    FormulaEditorPanel(String id,GLCompositeGraphRegistry groups,GLHistoryManager history,FormulaRuntime runtime,Runnable changed,java.util.concurrent.CompletionStage<Void> readiness){
        assetId=id;this.groups=groups;this.history=history;this.runtime=runtime;this.changed=changed;
        addGL(status);status.setText(AppText.text("formula.preparing"));
        readiness.whenComplete((ignored,failure)->{
            Runnable show=()->{
                if(closed||groups.findAsset(assetId).isEmpty())return;
                if(failure!=null){status.setText(AppText.text("preparation.failed"));status.setToolTipText(failure.getMessage());return;}
                initialize();resized(getWidth(),getHeight());
            };
            if(java.awt.EventQueue.isDispatchThread())show.run();else java.awt.EventQueue.invokeLater(show);
        });
    }
    private void initialize(){
        code=FormulaEditorPreparation.acquire();
        for(var c:List.of(code,apply,format,live,ports,showConsole,pauseConsole,console,language))addGL(c);debounce.setRepeats(false);
        console.setEditable(false);
        console.setVisible(false);
        showConsole.addActionListener(e->{
            updateConsoleTimer();
            resized(getWidth(),getHeight());
        });
        pauseConsole.addActionListener(e->updateConsoleTimer());
        var initial=asset();
        code.configureDocument(java.net.URI.create("easyknack-formula:/"+assetId),new FormulaLanguage(FormulaGroups.ports(initial),FormulaGroups.version(initial)));
        code.setNavigationHandler(location->{if("easyknack-formula-help".equals(location.uri().getScheme()))DocumentationViewer.show(code,"user/en/formula-language.md",location.uri().getPath().substring(1));});
        schema=List.copyOf(initial.compositeDescriptor().portMappings());
        language.setSelectedItem(FormulaGroups.cpp(initial)?"C++":"Formula");
        language.addActionListener(e->{
            if(updating)return;
            debounce.stop();
            if(cppSession!=null){cppSession.close();cppSession=null;}
            cppBuilding=false;error="";
            refresh();
        });
        apply.addActionListener(e->apply());format.addActionListener(e->code.formatCode());
        live.addActionListener(e->{if(updating)return;var a=asset();var meta=new HashMap<>(a.metadata());meta.put(FormulaGroups.LIVE,GLNodeValue.of(live.isSelected()));groups.replaceAsset(FormulaGroups.metadata(a,meta));if(live.isSelected())debounce.restart();else debounce.stop();changed.run();});
        code.getDocument().addDocumentListener((d,c)->{if(updating)return;error="";var a=asset();var meta=new HashMap<>(a.metadata());meta.put(cppMode()?FormulaGroups.CPP_DRAFT:FormulaGroups.DRAFT,GLNodeValue.of(code.getText()));groups.replaceAsset(FormulaGroups.metadata(a,meta));if(!cppMode()&&live.isSelected())debounce.restart();refresh();changed.run();});
        refresh();
    }
    private GLNodeGraphAsset asset(){return groups.findAsset(assetId).orElseThrow();}
    void refresh(){if(closed||code==null||updating)return;updating=true;try{
        var a=asset();var current=a.compositeDescriptor().portMappings();
        boolean cpp=cppMode();
        if(cpp){
            boolean languageChanged=code.getLanguage()!=GLCodeLanguages.CPP;
            if(languageChanged)code.setLanguage(GLCodeLanguages.CPP);
            if(languageChanged||!Objects.equals(schema,current)){
                schema=List.copyOf(current);
                attachClangd();
            }
        }
        else if(code.getLanguage()==GLCodeLanguages.CPP||!Objects.equals(schema,current)){schema=List.copyOf(current);try{code.configureDocument(java.net.URI.create("easyknack-formula:/"+assetId),new FormulaLanguage(FormulaGroups.ports(a),FormulaGroups.version(a)));}catch(RuntimeException e){error=e.getMessage();}}
        String draft=cpp?FormulaGroups.cppDraft(a):FormulaGroups.draft(a);if(!code.getText().equals(draft))code.setText(draft);
        live.setSelected(new NodeState(a.metadata()).flag(FormulaGroups.LIVE,true));
        String names=current.stream().map(p->FormulaGroups.codeName(p)+" ("+p.publicPort().id()+")").collect(java.util.stream.Collectors.joining("  ·  "));
        ports.setText(names);ports.setToolTipText(names);var edit=FormulaGroups.editState(a);
        live.setEnabled(!cpp);
        if(cpp){
            status.setText(!error.isEmpty()?error:cppBuilding?AppText.text("formula.compiling"):runtime.status(a));
            status.setToolTipText(status.getText()+"\n"+clangdStatus);
            apply.setEnabled(!cppBuilding);
            return;
        }
        String state=!edit.valid()?AppText.text("formula.invalidDraft"):edit.applied()?AppText.text("formula.applied"):AppText.text("formula.notApplied");
        status.setText(state+" — "+(!error.isEmpty()?error:!edit.valid()?edit.error():runtime.status(a)));status.setToolTipText(status.getText());
        apply.setEnabled(edit.valid()&&(!edit.applied()||FormulaGroups.cpp(a)));
    }finally{updating=false;}}
    void apply(){
        if(closed||code==null)return;
        if(cppMode()){applyCpp();return;}
        debounce.stop();try{var before=asset();var after=FormulaGroups.accept(before,code.getText());error="";
            if(!after.metadata().equals(before.metadata()))history.perform(AppText.text("formula.apply"),()->replace(after),()->replace(before));
            else changed.run();
        }catch(RuntimeException e){error=e.getMessage();}refresh();
    }
    private void applyCpp(){
        if(cppBuilding)return;
        try{
            String source=code.getText();
            var acceptedPorts=FormulaGroups.ports(asset());
            var program=FormulaGroups.cppProgram(source,acceptedPorts);
            if(cppSession!=null)cppSession.close();
            cppBuilding=true;error="";
            cppSession=runtime.session(result->{
                if(result.phase()!=FormulaLiveSession.Phase.READY&&result.phase()!=FormulaLiveSession.Phase.ERROR)return;
                cppBuilding=false;
                var before=asset();
                if(!source.equals(FormulaGroups.cppDraft(before))||!acceptedPorts.equals(FormulaGroups.ports(before))){refresh();return;}
                if(result.phase()==FormulaLiveSession.Phase.ERROR){error=result.error();refresh();return;}
                FormulaGroups.libraries.put(FormulaGroups.key(program),com.vin.easyknack.nodes.FormulaNode.hex(result.active().nativeCode().library().toString()));
                var meta=new HashMap<>(before.metadata());
                meta.put(FormulaGroups.MODE,GLNodeValue.of("cpp"));
                meta.put(FormulaGroups.CPP_SOURCE,GLNodeValue.of(source));
                meta.put(FormulaGroups.PORTS,FormulaGroups.storedPorts(acceptedPorts));
                var after=FormulaGroups.metadata(before,meta);
                history.perform(AppText.text("formula.apply"),()->replace(after),()->replace(before));
            });
            cppSession.submit(program,0);
        }catch(RuntimeException failure){cppBuilding=false;error=failure.getMessage();}
        refresh();
    }
    private void replace(GLNodeGraphAsset a){groups.replaceAsset(a);refresh();changed.run();}
    @Override protected void resized(float w,float h){if(code==null){status.setBounds(12,12,Math.max(0,w-24),40);return;}apply.setBounds(12,10,110,28);format.setBounds(130,10,110,28);live.setBounds(252,10,110,28);showConsole.setBounds(370,10,90,28);language.setBounds(464,10,108,28);ports.setBounds(12,44,Math.max(0,w-24),24);
        float consoleHeight=showConsole.isSelected()?28+Math.min(150,Math.max(0,(h-146)/3)):0;
        console.setVisible(showConsole.isSelected());
        pauseConsole.setVisible(showConsole.isSelected());
        pauseConsole.setBounds(12,h-40-consoleHeight,Math.max(0,w-24),28);
        console.setBounds(12,h-12-consoleHeight,Math.max(0,w-24),Math.max(0,consoleHeight-28));
        code.setBounds(12,74,Math.max(0,w-24),Math.max(0,h-118-consoleHeight));status.setBounds(12,Math.max(0,h-34),Math.max(0,w-24),24);}
    @Override protected void record(com.vingame.glswing.rendering.GLContext2D c){}
    private void attachClangd(){
        if(clangd!=null){bindClangd();return;}
        if(clangdRequested)return;
        clangdRequested=true;
        java.util.concurrent.CompletableFuture.supplyAsync(()->{
            try{return new FormulaClangd(com.vin.easyknack.plugins.PluginManager.current().formulaCompiler());}
            catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
        }).whenComplete((server,failure)->java.awt.EventQueue.invokeLater(()->{
            if(closed){if(server!=null)java.util.concurrent.CompletableFuture.runAsync(server::close);return;}
            clangd=server;
            clangdStatus=failure==null?"clangd":AppText.text("formula.cpp.clangdUnavailable")+" "+failure.getCause();
            if(server!=null&&cppMode())bindClangd();
            refresh();
        }));
    }
    private void bindClangd(){
        try{clangd.setPorts(FormulaGroups.ports(asset()));}
        catch(IllegalArgumentException invalid){clangd.setPorts(List.of());}
        code.setDiagnosticProvider(clangd,clangd.uri());
    }
    public void close(){closed=true;consoleTimer.stop();debounce.stop();if(cppSession!=null)cppSession.close();if(code!=null)code.clearDiagnosticProvider();if(clangd!=null)java.util.concurrent.CompletableFuture.runAsync(clangd::close);}
}
