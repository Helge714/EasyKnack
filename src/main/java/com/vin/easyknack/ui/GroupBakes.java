package com.vin.easyknack.ui;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import java.lang.ref.WeakReference;
import com.vin.easyknack.nodes.*;
import com.vin.easyknack.plugins.*;
import com.vingame.glswing.node.model.*;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.composite.*;
import com.vingame.glswing.component.GLContainer;
import com.vingame.glswing.ui.*;

/** EDT-owned local bake state. Documents always retain the original editable graph. */
final class GroupBakes implements AutoCloseable {
    void addTriggerAliases(Map<String,List<String>> aliases){
        var hosts=new HashMap<>(aliases);
        entries.forEach((id,entry)->{
            if(entry.enabled&&entry.source!=null)for(String host:hosts.getOrDefault(id.toString(),List.of()))
                entry.source.manualTargets().forEach((source,targets)->{
                    var resolved=aliases.computeIfAbsent(source,key->new ArrayList<>());
                    for(String target:targets)resolved.add(host+"/"+target);
                    var scoped=aliases.computeIfAbsent(id+"/"+source,key->new ArrayList<>());
                    for(String target:targets)scoped.add(host+"/"+target);
                });
        });
    }
    static final String SAVED="easyknack.bakedGroups";
    private final Set<GLNodeId> restoring=new LinkedHashSet<>();
    private final javax.swing.Timer restoreTimer=new javax.swing.Timer(150,e->restoreNext());
    void restore(GLNodeGraphDocument doc){
        for(var asset:NodeDocuments.assets(doc)){var value=asset.metadata().get(SAVED);if(value!=null)for(String id:value.toJavaValue().toString().split(","))try{restoring.add(GLNodeId.parse(id));}catch(IllegalArgumentException ignored){}}
        if(!restoring.isEmpty())restoreTimer.start();
    }
    private void restoreNext(){if(busy)return;if(restoring.isEmpty()){restoreTimer.stop();return;}var id=restoring.iterator().next();restoring.remove(id);bake(id);}
    String saved(GLNodeGraphSnapshot graph){return graph.nodes().stream().map(GLGraphNode::id).filter(id->restoring.contains(id)||(entries.containsKey(id)&&entries.get(id).wanted)).map(id->id.value().toString()).sorted().collect(java.util.stream.Collectors.joining(","));}
    private static Map<String,GLNodeValue> dspMetadata(Map<String,GLNodeValue> source){var result=new HashMap<>(source);result.remove(SAVED);result.remove(FormulaGroups.DRAFT);result.remove(FormulaGroups.LIVE);return result;}
    static final String PROPERTY="easyknack.bake";
    interface Builder { PluginManager.Build build(Map<String,String> files,Consumer<String> progress)throws Exception; }
    private static final class Entry {
        Object key,loadedKey; GroupSourceExporter.Export source; BasicNode definition;
        boolean enabled,wanted; String status="Not baked";
    }
    private final Supplier<GLNodeGraphDocument> document;
    private final Builder builder;
    private final Runnable changed;
    private final ExecutorService worker=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"EasyKnack group bake");t.setDaemon(true);return t;});
    private final Map<GLNodeId,Entry> entries=new HashMap<>();
    private final List<WeakReference<Panel>> panels=new ArrayList<>();
    private boolean busy,closed;private long generation;
    private double buildProgress;
    private GLNodeId baking;
    static double progressFor(String stage){
        var cpp=java.util.regex.Pattern.compile("C\\+\\+ (\\d+)/(\\d+):").matcher(stage);
        if(cpp.find())return .25+.55*(Integer.parseInt(cpp.group(1))-1)/Math.max(1.,Integer.parseInt(cpp.group(2)));
        if(stage.contains("Linking C++"))return .8;
        if(stage.equals(AppText.literal("Checking audio host and parameter contracts")))return .9;
        if(stage.equals(AppText.literal("Plugin build complete"))||stage.equals(AppText.literal("Loading cached plugins")))return .95;
        if(stage.equals(AppText.literal("Compiling Java nodes")))return .2;
        if(stage.equals(AppText.literal("Preparing plugin build")))return .1;
        return 0;
    }
    private java.nio.file.Path host;
    private Set<String> loadedProcessors=Set.of();
    GroupBakes(Supplier<GLNodeGraphDocument> document,Builder builder,Runnable changed){this.document=document;this.builder=builder;this.changed=changed;}
    java.nio.file.Path host(){return host;}
    boolean busy(){return busy;}
    String status(GLNodeId id){var e=entries.get(id);String text=AppText.literal(e==null?"Not baked":e.status);return e!=null&&e.enabled&&e.source!=null?text+" · "+AppText.text(e.source.oscillatorKernel()?"bake.optimization.adaptive":"bake.optimization.general"):text;}
    String optimizationHint(GLNodeId id){var e=entries.get(id);return e!=null&&e.enabled&&e.source!=null?AppText.text(e.source.oscillatorKernel()?"bake.optimization.adaptive.help":"bake.optimization.general.help"):"";}
    boolean enabled(GLNodeId id){var e=entries.get(id);return e!=null&&e.enabled;}
    void register(GLNodePropertySchemaRegistry schemas,GLCompositeGraphRegistry registry){
        for(var d:registry.composites()){
            var properties=new ArrayList<>(schemas.properties(d.nodeTypeId()));
            if(properties.stream().noneMatch(p->p.id().equals(PROPERTY))){
                properties.add(new GLCustomNodeProperty(PROPERTY,"Bake",(node,writer)->new Panel(node.id()),(control,node)->((Panel)control).refresh()));
                schemas.register(d.nodeTypeId(),properties);
            }
        }
    }
    private static GLGraphNode find(GLNodeGraphDocument doc,GLNodeId id){
        return NodeDocuments.assets(doc).stream().flatMap(a->a.graph().nodes().stream()).filter(n->n.id().equals(id)).findFirst().orElse(null);
    }
    /** Geometry/revisions do not invalidate DSP; properties and nested definitions do. */
    static Object key(GLNodeGraphDocument doc,GLNodeId id){
        var node=find(doc,id);if(node==null)return null;
        var assets=new HashMap<String,GLNodeGraphAsset>();
        for(var a:NodeDocuments.assets(doc))if(a.compositeDescriptor()!=null)assets.put(a.compositeDescriptor().nodeTypeId(),a);
        var signature=compilationNode(doc,node);
        var parts=new ArrayList<Object>();parts.add(List.of(signature.typeId(),signature.properties()));
        collect(node.typeId(),assets,new HashSet<>(),parts);
        // Outer interfaces can change how a nested instance is bound.
        for(var a:NodeDocuments.assets(doc))if(a.graph().findNode(id).isPresent()&&a.compositeDescriptor()!=null)parts.add(a.compositeDescriptor());
        return List.copyOf(parts);
    }
    static GLGraphNode compilationNode(GLNodeGraphDocument doc,GLGraphNode node){
        var registry=new GLCompositeGraphRegistry();NodeDocuments.assets(doc).forEach(registry::registerAsset);
        var descriptor=registry.findComposite(node.typeId()).orElse(null);if(descriptor==null)return clean(node);
        var signature=clean(node);
        var definition=registry.findAsset(descriptor.assetId()).orElse(null);
        if(definition!=null)for(var port:definition.compositeDescriptor().portMappings())
            if(port.publicPort().direction()==GLPortDirection.INPUT && (port.presentation().inputEditorId().equals(GLNodeInputEditorRegistry.SLIDER)||GroupInputSettings.checkbox(port)||GroupVectorEditors.isVector(port)||!GroupEditorCopies.targets(port).isEmpty()))
                signature=signature.withoutProperty(GroupUnits.key(port.publicPort().id()));
        if(definition!=null){
            for(var choice:GroupChoices.choices(definition,registry))signature=signature.withoutProperty(choice.id());}
        var identity=node.typeId()+new TreeMap<>(signature.properties());
        var id=new GLNodeId(UUID.nameUUIDFromBytes(identity.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        return new GLGraphNode(id,signature.typeId(),signature.properties());
    }
    private static GLGraphNode withoutProvenance(GLGraphNode node){
        for(var key:List.copyOf(node.properties().keySet()))if(key.startsWith(GLGraphNode.AUTOMATIC_PREFIX)||key.startsWith(GLGraphNode.AUTOMATIC_DEFAULT_PREFIX))node=node.withoutProperty(key);
        return node;
    }
    private static GLGraphNode clean(GLGraphNode n){return withoutProvenance(n).withoutProperty(PROPERTY).withoutProperty(GLNodeState.HIDDEN).withoutProperty(GLNodeState.MUTED);}
    private static void collect(String type,Map<String,GLNodeGraphAsset> assets,Set<String> seen,List<Object> parts){
        var a=assets.get(type);if(a==null||!seen.add(type))return;
        // Internal mute changes do affect the exported sound.
        parts.add(List.of(a.id(),a.compositeDescriptor(),a.graph().nodes().stream().map(n->withoutProvenance(n).withoutProperty(PROPERTY).withoutProperty(GLNodeState.HIDDEN)).toList(),a.graph().connections(),dspMetadata(a.metadata())));
        for(var n:a.graph().nodes())collect(n.typeId(),assets,seen,parts);
    }
    private void reuse(GLNodeGraphDocument doc){
        var available=new HashMap<Object,Entry>();
        entries.values().stream().filter(e->e.enabled&&e.key!=null).forEach(e->available.put(e.key,e));
        var types=new HashSet<String>();var controlled=new HashSet<GLNodeId>();
        for(var asset:NodeDocuments.assets(doc))if(asset.compositeDescriptor()!=null){types.add(asset.compositeDescriptor().nodeTypeId());asset.compositeDescriptor().propertyMappings().forEach(p->controlled.add(p.internalNodeId()));}
        for(var asset:NodeDocuments.assets(doc))for(var node:asset.graph().nodes()){
            if(!types.contains(node.typeId())||controlled.contains(node.id()))continue;
            var old=entries.get(node.id());
            if(old!=null&&old.key!=null)continue;
            var shared=available.get(key(doc,node.id()));if(shared==null)continue;
            var e=new Entry();e.key=shared.key;e.loadedKey=shared.loadedKey;e.source=shared.source;e.definition=shared.definition;e.enabled=true;e.wanted=true;e.status=shared.status;entries.put(node.id(),e);
        }
    }
    void validate(){
        if(closed||entries.isEmpty())return;var doc=document.get();boolean invalid=false;
        for(var item:entries.entrySet()){
            var e=item.getValue();
            if(e.key!=null&&!Objects.equals(e.key,key(doc,item.getKey()))){
                e.key=null;e.wanted=false;e.enabled=false;e.status="Changed — bake again";invalid=true;
            }
        }
        if(invalid)generation++;
        reuse(doc);refresh();
    }
    void reset(){restoreTimer.stop();restoring.clear();generation++;entries.clear();host=null;loadedProcessors=Set.of();refresh();}
    void disable(GLNodeId id){
        var e=entries.get(id);if(e==null)return;
        generation++;e.wanted=false;e.enabled=false;e.status="Disabled";refresh();changed.run();
    }
    void bake(GLNodeId id){
        bake(id,false);
    }
    void bake(GLNodeId id,boolean force){
        if(closed||busy)return;
        validate();if(enabled(id)&&!force)return;var doc=document.get();var node=find(doc,id);
        if(node==null)return;
        var entry=entries.computeIfAbsent(id,k->new Entry());
        try {
            for(var asset:NodeDocuments.assets(doc))if(asset.compositeDescriptor()!=null)
                if(asset.compositeDescriptor().propertyMappings().stream().anyMatch(p->p.internalNodeId().equals(id)))
                    throw new IllegalArgumentException(com.vin.easyknack.i18n.AppText.literal("This instance has properties controlled by its parent group. Bake the parent group instead."));
            var currentKey=key(doc,id);
            if(!force&&entry.definition!=null&&Objects.equals(entry.key,currentKey)&&Objects.equals(entry.loadedKey,currentKey)&&loadedProcessors.contains(entry.definition.processor().id())){
                entry.enabled=true;entry.wanted=true;entry.status="Baked (cached)";refresh();changed.run();return;
            }
            if(!force){var shared=entries.values().stream().filter(e->e!=entry&&e.enabled&&Objects.equals(e.key,currentKey)).findFirst().orElse(null);
                if(shared!=null){entry.key=currentKey;entry.loadedKey=shared.loadedKey;entry.source=shared.source;entry.definition=shared.definition;entry.enabled=true;entry.wanted=true;entry.status=shared.status;refresh();changed.run();return;}
            }
            entry.source=GroupSourceExporter.create(doc,node,true);entry.key=currentKey;entry.enabled=false;entry.wanted=true;
        }catch(Exception failure){entry.status=AppText.literal("Bake failed: ")+failure.getMessage();refresh();return;}
        var requested=new LinkedHashMap<GLNodeId,Entry>();
        entries.forEach((key,value)->{if(value.enabled||key.equals(id))requested.put(key,Objects.equals(value.key,entry.key)?entry:value);});
        var files=new TreeMap<String,String>();var names=new ArrayList<String>();
        for(var e:requested.values()){
            names.add("com.vin.easyknack.nodes."+e.source.className());
            e.source.files().forEach((path,text)->{if(path.startsWith("java/")||path.startsWith("native/"))files.put(path,text);});
        }
        files.put("plugin.properties",new PluginManifest("easyknack_local_bakes","1",names.stream().distinct().toList()).text());
        // A fresh content-addressed build also has a fresh executable path. Never
        // overwrite a cached host that may still be running on Windows.
        if(force)files.put("bake-request.txt",UUID.randomUUID().toString());
        long ticket=++generation;busy=true;baking=id;buildProgress=0;entry.status="Compiling…";refresh();
        worker.execute(()->{
            try {
                var build=builder.build(Map.copyOf(files),progress->javax.swing.SwingUtilities.invokeLater(()->{
                    if(!closed&&ticket==generation){entry.status=progress;buildProgress=Math.max(buildProgress,progressFor(progress));refresh();}
                }));
                javax.swing.SwingUtilities.invokeLater(()->{
                    if(closed)return;busy=false;validate();
                    if(ticket!=generation){for(var e:requested.values())if(!e.enabled&&e.key!=null)e.status="Bake cancelled - graph changed";refresh();return;}
                    try {
                        var definitions=new HashMap<GLNodeId,BasicNode>();
                        requested.forEach((key,e)->definitions.put(key,build.definitions().stream()
                            .filter(d->d.processor().id().equals(e.source.definition().processor().id()))
                            .findFirst().orElseThrow(()->new IllegalStateException(com.vin.easyknack.i18n.AppText.literal("Compiled group definition missing")))));
                        NodeRegistry.installPlugins(build.definitions());host=build.host();
                        loadedProcessors=build.definitions().stream().map(d->d.processor().id()).collect(java.util.stream.Collectors.toUnmodifiableSet());
                        requested.forEach((key,e)->{
                            var target=entries.get(key);target.source=e.source;target.loadedKey=e.key;target.definition=definitions.get(key);target.enabled=true;target.status=build.cached()?"Baked (cached)":"Baked";
                        });
                    } catch(Exception failure) {
                        entry.enabled=false;entry.wanted=false;entry.status=AppText.literal("Bake failed: ")+failure.getMessage();
                    }
                    reuse(document.get());refresh();changed.run();
                });
            }catch(Exception failure){javax.swing.SwingUtilities.invokeLater(()->{
                if(closed)return;busy=false;
                if(ticket==generation){entry.enabled=false;entry.wanted=false;entry.status=AppText.literal("Bake failed: ")+failure.getMessage();}
                refresh();changed.run();
            });}
        });
    }
    /** Substitute only in the transient execution graph, never in the document. */
    GLNodeGraphAsset apply(GLNodeGraphAsset asset){
        var replacements=new HashMap<GLNodeId,Entry>();
        for(var n:asset.graph().nodes()){
            var e=entries.get(n.id());if(e!=null&&e.enabled&&!GLNodeState.isMuted(n))replacements.put(n.id(),e);
        }
        if(replacements.isEmpty())return asset;
        BiFunction<GLNodeEndpoint,Boolean,GLNodeEndpoint> endpoint=(old,input)->{
            var e=replacements.get(old.nodeId());if(e==null)return old;
            var source=e.source.source();
            var n=asset.graph().findNode(old.nodeId()).orElseThrow();
            var descriptor=NodeDocuments.assets(source).stream().map(GLNodeGraphAsset::compositeDescriptor).filter(Objects::nonNull).filter(d->d.nodeTypeId().equals(n.typeId())).findFirst().orElseThrow();
            var ports=descriptor.portMappings().stream().filter(p->!GroupInputs.editorOnly(p)&&(p.publicPort().direction()==GLPortDirection.INPUT)==input).toList();
            for(int i=0;i<ports.size();i++)if(ports.get(i).publicPort().id().equals(old.portId()))return new GLNodeEndpoint(old.nodeId(),(input?"input_":"output_")+i);
            throw new IllegalArgumentException(com.vin.easyknack.i18n.AppText.literal("Baked group port changed"));
        };
        var graph=asset.graph();var nodes=graph.nodes().stream().map(n->{var e=replacements.get(n.id());return e==null?n:replacement(n,e);}).toList();
        var wires=graph.connections().stream().map(c->new GLGraphConnection(c.id(),endpoint.apply(c.output(),false),endpoint.apply(c.input(),true))).toList();
        var descriptor=asset.compositeDescriptor();
        if(descriptor!=null)descriptor=new GLCompositeNodeDescriptor(descriptor.nodeTypeId(),descriptor.assetId(),descriptor.minimumAssetVersion(),
            descriptor.portMappings().stream().map(p->p.withEndpoints(p.internalEndpoints().stream().map(e->endpoint.apply(e,p.publicPort().direction()==GLPortDirection.INPUT)).toList())).toList(),descriptor.properties(),descriptor.propertyMappings().stream().map(m->{
                var entry=replacements.get(m.internalNodeId());if(entry==null)return m;
                var definition=(GroupSourceExporter.ExportDefinition)entry.source.definition();
                var choice=definition.choices.stream().filter(c->c.property().equals(m.internalPropertyId())).findFirst();
                if(choice.isPresent())return new GLCompositePropertyMapping(m.publicPropertyId(),m.internalNodeId(),choice.get().id().value(),m.values());
                var parameter=definition.coupled.stream().filter(p->p.property().equals(m.internalPropertyId())).findFirst();
                return parameter.isPresent()?new GLCompositePropertyMapping(m.publicPropertyId(),m.internalNodeId(),parameter.get().id().value(),m.values()):m;
            }).toList());
        return new GLNodeGraphAsset(asset.id(),asset.version(),asset.kind(),new GLNodeGraphSnapshot(graph.graphId(),graph.revision(),nodes,wires),asset.viewState(),asset.metadata(),descriptor);
    }
    private GLGraphNode replacement(GLGraphNode node,Entry entry){
        var values=new HashMap<>(entry.definition.defaults());
        var registry=new GLCompositeGraphRegistry();NodeDocuments.assets(entry.source.source()).forEach(registry::registerAsset);
        var descriptor=registry.findComposite(node.typeId()).orElseThrow();
        var definition=(GroupSourceExporter.ExportDefinition)entry.source.definition();
        for(var port:definition.inputs)if(port.editor() instanceof Editor.Slider||port.editor() instanceof Editor.Toggle){
            var assignment=node.properties().get(MidiDriverBinding.key(GroupUnits.key(port.mapping().publicPort().id())));
            if(assignment!=null)values.put(MidiDriverBinding.key(port.id().value()),assignment);
            var mapping=port.mapping();var base=GroupUnits.base(registry,descriptor,mapping);
            var options=new NodeState(mapping.presentation().editorOptions());
            double value=new NodeState(node.properties()).number(GroupUnits.key(mapping.publicPort().id()),options.number("default",0));
            values.put(port.id().value(),GLNodeValue.of(port.editor() instanceof Editor.Toggle ? (value==0?0.0:1.0) : base.convert(value,((Editor.Slider)port.editor()).formats().stored())));
        }
        for(var port:definition.inputs)if(port.editor() instanceof VectorEditor)values.put(port.id().value(),node.properties().getOrDefault(GroupUnits.key(port.mapping().publicPort().id()),port.editor().defaultValue()));
        for(var choice:definition.choices)values.put(choice.id().value(),node.properties().getOrDefault(choice.property(),choice.editor().defaultValue()));
        for(var parameter:definition.coupled)if(!(parameter.editor() instanceof Editor.Trigger)){
            var value=node.properties().getOrDefault(parameter.property(),parameter.editor().defaultValue());
            if(parameter.editor() instanceof Editor.Toggle)value=GLNodeValue.of(((Number)value.toJavaValue()).doubleValue()==0?0.:1.);
            values.put(parameter.id().value(),value);
        }
        return new GLGraphNode(node.id(),entry.definition.registration().id(),values);
    }
    private void refresh(){panels.removeIf(ref->ref.get()==null);for(var ref:panels){var panel=ref.get();if(panel!=null)panel.refresh();}}
    @Override public void close(){closed=true;restoreTimer.stop();generation++;worker.shutdownNow();panels.clear();}
    final class Panel extends GLContainer {
        final GLContainer progress=new GLContainer(){
            @Override protected void record(com.vingame.glswing.rendering.GLContext2D c){
                c.fillRect(0,0,getWidth(),getHeight(),getGLTheme().menuBarStyle().background());
                double value=busy&&id.equals(baking)?buildProgress:enabled(id)?1:0;
                c.fillRect(0,0,(float)(getWidth()*value),getHeight(),ApplicationTheme.current().color("accent.focus"));
            }
        };
        final GLNodeId id;final GLLabel status=new GLLabel(com.vin.easyknack.i18n.AppText.literal("Not baked"));final GLButton bake=new GLButton(com.vin.easyknack.i18n.AppText.literal("Bake")),disable=new GLButton(com.vin.easyknack.i18n.AppText.literal("Disable bake")),force=new GLButton(com.vin.easyknack.i18n.AppText.literal("Force rebuild"));
        Panel(GLNodeId id){this.id=id;addGL(status);addGL(progress);addGL(bake);addGL(disable);addGL(force);setPreferredGLSize(220,100);panels.add(new WeakReference<>(this));
            bake.addActionListener(e->GroupBakes.this.bake(id));disable.addActionListener(e->GroupBakes.this.disable(id));force.addActionListener(e->GroupBakes.this.bake(id,true));refresh();}
        void refresh(){boolean showing=busy&&id.equals(baking);progress.setVisible(showing);setPreferredGLSize(220,showing?112:100);resized(getWidth(),getHeight());progress.invalidateRecording();status.setText(GroupBakes.this.status(id));status.setToolTipText(GroupBakes.this.status(id)+"\n"+(enabled(id)?optimizationHint(id):AppText.text("bake.progress.help")));bake.setToolTipText(com.vin.easyknack.i18n.AppText.literal("Compile this editable group. Switching hosts briefly interrupts audio. ")+GroupBakes.this.status(id)+(host==null?"":"\nAudio host: "+host));bake.setEnabled(!busy&&!closed&&!enabled(id));disable.setEnabled(!busy&&enabled(id));force.setEnabled(!busy&&!closed);force.setToolTipText(com.vin.easyknack.i18n.AppText.literal("Regenerate and compile this group without reusing a cached build. Switching hosts briefly interrupts audio."));}
        @Override protected void record(com.vingame.glswing.rendering.GLContext2D context){}
        @Override protected void resized(float w,float h){status.setBounds(0,0,w,26);progress.setBounds(0,28,w,6);float top=progress.isVisible()?42:30;bake.setBounds(0,top,w*.48f,28);disable.setBounds(w*.5f,top,w*.5f,28);force.setBounds(0,top+32,w,28);}
    }
}
