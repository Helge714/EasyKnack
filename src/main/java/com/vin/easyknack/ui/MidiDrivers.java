package com.vin.easyknack.ui;

import com.vin.easyknack.audio.*;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.component.*;
import com.vingame.glswing.history.*;
import com.vingame.glswing.node.model.*;
import com.vingame.glswing.ui.*;
import java.util.*;

/** Document-scoped MIDI remote control. All model writes occur on the EDT. */
public final class MidiDrivers implements AutoCloseable {
    static final String ROOT="";
    private static final Map<GLHistoryManager,MidiDrivers> owners=new WeakHashMap<>();
    record Address(String asset,GLNodeId node,String property){}
    record Spec(Editor editor,String port,Runnable action){}
    private record Runtime(MidiDriverBinding binding,DriverRuntime state){}
    private final WorkspaceController owner;
    final OscDrivers osc;
    private final Map<Address,Runtime> runtime=new HashMap<>();
    private final Map<Address,GLNodeValue> external=new LinkedHashMap<>();
    private record LiveRoute(Address address, DriverBinding binding,
                             List<ControlMetadata.Destination> destinations,
                             GLDriverTarget target, DriverRuntime runtime, boolean checkbox, List<DriverChoices.Choice> choices) {}
    private record LiveRouting(List<LiveRoute> routes, AudioHostService host,
            java.util.function.Function<Map<Address,GLNodeValue>,String> compile) {}
    private final java.util.concurrent.ThreadPoolExecutor configurationWorker=new java.util.concurrent.ThreadPoolExecutor(
            1,1,0,java.util.concurrent.TimeUnit.MILLISECONDS,new java.util.concurrent.ArrayBlockingQueue<>(256),
            task->{var thread=new Thread(task,"EasyKnack driver configuration");thread.setDaemon(true);return thread;});
    private final Map<Address,GLNodeValue> configurationValues=new LinkedHashMap<>();
    private boolean configurationDirty;
    private volatile LiveRouting liveRouting=new LiveRouting(List.of(),null,null);
    private record DisplayValue(LiveRoute route, GLNodeValue value) {}
    private final java.util.concurrent.ConcurrentHashMap<Address,DisplayValue> displayValues =
            new java.util.concurrent.ConcurrentHashMap<>();
    private final javax.swing.Timer displayTimer=new javax.swing.Timer(33,e->publishDisplay());
    private final AutoCloseable liveMidi;

    synchronized void installLiveRoutes(Map<String,List<ControlMetadata.Destination>> destinations,AudioHostService host,java.util.function.Function<Map<Address,GLNodeValue>,String> compiler){
        var routes=new ArrayList<LiveRoute>();
        var candidates=new LinkedHashMap<Address,DriverBinding>();
        candidates.putAll(bindings());
        candidates.putAll(osc.assignments());
        candidates.forEach((address,binding)->{
            var output=destinations.get(ControlMetadata.driverOrigin(address.asset().isEmpty()?"easyknack.root":address.asset(),address.node(),address.property()));
            if(blocked(address)||!binding.enabled())return;
            var target=target(address);
            if(target==null)return;
            if(target.kind()==GLDriverTarget.Kind.ACTION){
                var previous=liveRouting.routes().stream().filter(route->route.address().equals(address)&&route.binding().equals(binding)).findFirst().orElse(null);
                routes.add(new LiveRoute(address,binding,List.of(),target,previous==null?new DriverRuntime():previous.runtime(),false,List.of()));
                return;
            }

            var previous=liveRouting.routes().stream().filter(route->route.address().equals(address)&&route.binding().equals(binding)).findFirst().orElse(null);
            var value=new double[]{previous==null?target.read():previous.target().read()};
            var editor=spec(address).editor();
            var choices=DriverChoices.of(editor);
            var local=switch(target.kind()){
                case CHOICE -> GLDriverTarget.choice(()->value[0],v->value[0]=v,choices::size);
                case TOGGLE -> GLDriverTarget.toggle(()->value[0],v->value[0]=v);
                default -> GLDriverTarget.number(()->value[0],v->value[0]=v,target.minimum(),target.maximum(),target.integral());
            };
            routes.add(new LiveRoute(address,binding,output==null?List.of():List.copyOf(output),local,previous==null?new DriverRuntime():previous.runtime(),editor instanceof Editor.CheckBox,choices));
        });
        configurationValues.clear();
        liveRouting=new LiveRouting(List.copyOf(routes),host,compiler);
        if(!displayTimer.isRunning())displayTimer.start();
    }

    boolean hasLiveRoute(Address address,DriverBinding binding){
        return liveRouting.routes().stream().anyMatch(route->route.address().equals(address)&&route.binding().equals(binding));
    }

    synchronized void receiveLiveOsc(OscInput.Event event){
        var routing=liveRouting;
        if(routing.host()==null)return;
        var frame=new ArrayList<String>();
        for(var route:routing.routes()){
            if(!(route.binding() instanceof OscDriverBinding binding)||!binding.matches(event))continue;
            var value=OscDriverBinding.number(event.message().arguments().get(binding.argument()));
            if(value!=null)addLiveValue(route,value,frame);
        }
        sendLiveFrame(routing,frame,event.receivedNanos(),0);
    }

    private synchronized void receiveLiveMidi(List<MidiDriverInput.Event> events){
        var routing=liveRouting;
        if(routing.host()==null)return;
        for(var event:events){
            var frame=new ArrayList<String>();
            for(var route:routing.routes()){
                if(!(route.binding() instanceof MidiDriverBinding binding)||!binding.device().equals(event.device()))continue;
                if(event.message()==255){
                    route.runtime().reset();
                    if(binding.hold()&&route.target().kind()==GLDriverTarget.Kind.TOGGLE)
                        updateLiveTarget(route,()->route.target().set(0),frame);
                    continue;
                }
                if(binding.channel()!=event.channel()||binding.number()!=event.number())continue;
                if(binding.cc()&&event.type()==0xb0)addLiveValue(route,event.value(),frame);
                else if(!binding.cc()&&binding.controls().mode()==DriverControlSettings.Mode.LEGACY_NOTE){
                    if(route.target().kind()==GLDriverTarget.Kind.ACTION&&event.on())captureTrigger(route.target()::pulse,frame);
                    else if(route.target().kind()==GLDriverTarget.Kind.CHOICE&&event.on())updateLiveTarget(route,route.target()::pulse,frame);
                    else if(route.target().kind()==GLDriverTarget.Kind.TOGGLE){
                        if(event.on())updateLiveTarget(route,()->{if(binding.hold())route.target().set(1);else route.target().pulse();},frame);
                        else if(event.off()&&binding.hold())updateLiveTarget(route,()->route.target().set(0),frame);
                    }
                }
                else if(!binding.cc()&&binding.controls().mode()!=DriverControlSettings.Mode.LEGACY_NOTE&&(event.on()||event.off()))
                    addLiveValue(route,event.off()?0:event.value(),frame);
            }
            sendLiveFrame(routing,frame,event.receivedNanos(),1);
        }
    }

    private void addLiveValue(LiveRoute route,double raw,List<String> frame){
        if(route.target().kind()==GLDriverTarget.Kind.ACTION){
            captureTrigger(()->route.runtime().accept(route.binding(),raw,route.target(),route.choices()),frame);
            return;
        }
        updateLiveTarget(route,()->route.runtime().accept(route.binding(),raw,route.target(),route.choices()),frame);
    }

    private void updateLiveTarget(LiveRoute route,Runnable update,List<String> frame){
        double before=route.target().read();
        update.run();
        double value=route.target().read();
        for(var destination:route.destinations()){
            double converted;
            try{converted=destination.convert().applyAsDouble(value);}
            catch(RuntimeException invalid){continue;}
            if(Double.isFinite(converted))frame.add(destination.node()+" "+destination.port()+" "+converted);
        }
        if(before!=value){
            var display=route.target().kind()==GLDriverTarget.Kind.CHOICE
                    ? GLNodeValue.of(route.choices().get((int)value).id())
                    : route.checkbox()?GLNodeValue.of(value!=0):GLNodeValue.of(value);
            displayValues.put(route.address(),new DisplayValue(route,display));
            configurationValues.put(route.address(),display);
            if(route.destinations().isEmpty())configurationDirty=true;
        }
    }

    private static void captureTrigger(Runnable action,List<String> frame){
        ManualTriggers.captureDriverTargets(action,id->frame.add(id+" 256 0"));
    }

    private void sendLiveFrame(LiveRouting routing,List<String> frame,long receivedNanos,int clock){
        if(configurationDirty){
            configurationDirty=false;
            var values=Map.copyOf(configurationValues);
            try{
                configurationWorker.execute(()->{
                    if(liveRouting!=routing)return;
                    try{
                        var command=routing.compile().apply(values);
                        synchronized(this){if(liveRouting==routing)routing.host().driverConfiguration(command);}
                    }catch(RuntimeException failure){
                        if(liveRouting==routing)routing.host().driverConfigurationError(failure.getMessage());
                    }
                });
            }catch(java.util.concurrent.RejectedExecutionException overflow){
                routing.host().driverConfigurationError("Driver configuration queue full");
            }
        }
        if(!frame.isEmpty())routing.host().driverValues(receivedNanos,clock,frame.size()+" "+String.join(" ",frame));
    }

    private void publishDisplay(){
        displayTimer.setDelay(1000/com.vin.easyknack.app.ApplicationSettings.driverDisplayRate());
        // Applying a graph snapshot can replace the focused text control.
        // Leave the latest display values queued until the edit ends.
        if(owner.workspace().editor().getGLFocusOwner() instanceof com.vingame.glswing.input.GLEditingHistoryTarget
                ||owner.workspace().propertyInspector().getGLFocusOwner() instanceof com.vingame.glswing.input.GLEditingHistoryTarget)return;
        var writes=new LinkedHashMap<Address,GLNodeValue>();
        var routes=liveRouting.routes();
        displayValues.forEach((address,update)->{
            if(displayValues.remove(address,update)&&routes.stream().anyMatch(current->current.address().equals(address)&&current.binding().equals(update.route().binding()))
                    &&!blocked(address)&&update.route().binding().equals(driverBinding(address))){
                writes.put(address,update.value());
                external.put(address,update.value());
            }
        });
        owner.writeExternalProperties(writes,"Parameter driver",false);
    }

    private Map<Address,GLNodeValue> driverWrites;

    void batchDriverWrites(Runnable receive) {
        var writes = new LinkedHashMap<Address,GLNodeValue>();
        driverWrites = writes;
        try {
            receive.run();
        } finally {
            driverWrites = null;
            owner.writeExternalProperties(writes, "Parameter driver");
        }
    }

    private Set<Address> suspended=Set.of();
    private final List<java.lang.ref.WeakReference<GLControl>> controls=new ArrayList<>();
    private final Map<GLControl,Address> addresses=new WeakHashMap<>();
    private final ArrayDeque<MidiDriverInput.Event> pending=new ArrayDeque<>();
    private final javax.swing.Timer timer=new javax.swing.Timer(16,e->flush());
    private final AutoCloseable subscription;
    private final GLHistoryManagerListener historyListener=h->{restoreExternal();refresh();};
    private Address learning;private GLDriverTarget.Kind learningKind;
    private GLDialog learnDialog;private boolean restoring,closed;
    MidiDrivers(WorkspaceController owner){
        this.owner=owner;osc=new OscDrivers(this,owner);liveMidi=MidiDriverInput.listenDriver(this::receiveLiveMidi);owners.put(owner.history(),this);owner.history().addListener(historyListener);
        subscription=MidiDriverInput.listen(events->{if(!closed){pending.addAll(events);if(!timer.isRunning())timer.start();}});
        timer.setRepeats(false);
    }
    static ControlInterpolationSettings documentDefaults(GLContainer panel){for(var owner:List.copyOf(owners.values()))if(!owner.closed&&inside(panel,owner.owner.workspace().propertyInspector()))return owner.owner.controlInterpolation;return null;}
    static MidiDrivers of(WorkspaceController owner){return owners.get(owner.history());}
    public static void attach(GLHistoryManager history,GLNodeId node,String property,GLContainer component){
        var owner=owners.get(history);if(owner!=null)owner.attach(node,property,component);
    }
    public static void attachInspector(GLNodeId node,String property,GLContainer component){
        java.awt.EventQueue.invokeLater(()->{
            attachInspectorNow(node,property,component);
        });
    }
    public static void attachInspectorNow(GLNodeId node,String property,GLContainer component){
        for(var owner:List.copyOf(owners.values()))if(!owner.closed&&inside(component,owner.owner.workspace().propertyInspector())&&owner.owner.workspace().currentGraph().snapshot().findNode(node).isPresent()){owner.attach(node,property,component);break;}
    }
    private static boolean inside(GLContainer component,GLContainer root){for(var current=component;current!=null;current=current.getGLParent() instanceof GLContainer parent?parent:null)if(current==root)return true;return false;}
    private void attach(GLNodeId node,String property,GLContainer component){
        if(!(component instanceof GLControl control))return;
        var address=new Address(owner.driverCurrentAsset(),node,property);var target=target(address);
        if(target==null)return;
        boolean fresh=!addresses.containsKey(control);addresses.put(control,address);control.setDriverTarget(target);
        if(!fresh){control.setDriverIndicator(driverBinding(address)!=null&&driverBinding(address).enabled(),"easyknack.signal.MIDI");return;}
        if(fresh)controls.add(new java.lang.ref.WeakReference<>(control));
        GLPopupMenu menu=control instanceof GLSlider slider?slider.getContextMenu():new GLPopupMenu();
        final GLMenuItem[] entry={null};
        control.setDriverContextMenu(()->{
            if(entry[0]!=null)menu.removeItem(entry[0]);
            entry[0]=menu.addItem(contextEntry(addresses.get(control),control));
            return menu;
        });
        control.setDriverIndicator(driverBinding(address)!=null&&driverBinding(address).enabled(),"easyknack.signal.MIDI");
    }
    private record CopiedDriver(DriverBinding binding, GLDriverTarget.Kind kind) {}
    private static CopiedDriver copiedDriver;

    GLMenuItem contextEntry(Address address, GLParent parent) {
        var driver = driverBinding(address);
        var entry = new GLMenuItem(AppText.text("driver.menu"));
        var actions = new GLPopupMenu();
        entry.setSubMenu(actions);
        if (driver == null) {
            actions.addItem(AppText.text("driver.add"), e -> showSettings(address, parent));
        } else {
            actions.addItem(AppText.text("driver.manage"), e -> showSettings(address, parent));
            actions.addItem(AppText.text(driver.enabled() ? "driver.deactivate" : "driver.activate"), e -> {
                var binding = driverBinding(address);
                if (binding != null) assignDriver(address, binding.withEnabled(!binding.enabled()));
            });
            actions.addItem(AppText.text("driver.delete"), e -> assignDriver(address, null));
            actions.addItem(AppText.text("driver.copy"), e -> {
                var binding = driverBinding(address);
                var target = target(address);
                if (binding != null && target != null) copiedDriver = new CopiedDriver(binding, target.kind());
            });
        }
        actions.addItem(AppText.text("driver.paste"), e -> {
            var copy = copiedDriver;
            if (canPaste(address, copy)) assignDriver(address, copy.binding());
        }).setEnabled(canPaste(address, copiedDriver));
        return entry;
    }

    private boolean canPaste(Address address, CopiedDriver copy) {
        var target = target(address);
        if (copy == null || target == null || copy.kind() != target.kind()) return false;
        var settings = copy.binding().controls();
        if (settings.mode() != DriverControlSettings.Mode.EXACT) return true;
        var ids = DriverChoices.of(spec(address).editor()).stream().map(DriverChoices.Choice::id).toList();
        return ids.containsAll(settings.choices().keySet());
    }
    GLGraphNode node(Address a){return owner.driverGraphs().getOrDefault(a.asset(),empty()).findNode(a.node()).orElse(null);}
    private static GLNodeGraphSnapshot empty(){return new GLNodeGraph().snapshot();}
    MidiDriverBinding binding(Address a){var node=node(a);var value=node==null?null:node.properties().get(MidiDriverBinding.key(a.property()));return value==null||OscDriverBinding.isOsc(value)?null:MidiDriverBinding.read(value);}
    Spec spec(Address a){
        var node=node(a);if(node==null)return null;
        var definition=NodeRegistry.find(node.typeId()).orElse(null);
        if(definition!=null){var row=definition.layout(new NodeState(node.properties())).rows().stream().filter(r->r.id().equals(a.property())).findFirst().orElse(null);
            return row==null||!row.isDriverAssignable()?null:new Spec(row.editor(),row.kind()==NodeBuilder.RowKind.INPUT?row.id():null,()->ManualTriggers.fireDriver(a.node().toString(),a.property()));}
        return owner.driverGroupSpec(node,a.property());
    }
    static boolean continuous(Spec spec){var editor=spec==null?null:spec.editor();if(editor instanceof UnitSlider u)editor=u.spec();return editor instanceof Editor.Slider s&&s.continuousChanges();}
    GLDriverTarget target(Address a){
        var spec=spec(a);if(spec==null)return null;final Editor original=spec.editor();Editor editor=original;
        java.util.function.Supplier<GLNodeValue> read=()->{if(driverWrites!=null&&driverWrites.containsKey(a))return driverWrites.get(a);var node=node(a);return node==null?original.defaultValue():node.properties().getOrDefault(a.property(),original.defaultValue());};
        java.util.function.Consumer<GLNodeValue> write=v->{external.put(a,v);if(driverWrites!=null)driverWrites.put(a,v);else owner.driverWrite(a.asset(),a.node(),a.property(),v);};
        if(editor instanceof UnitSlider u)editor=u.spec();
        if(editor instanceof Editor.Slider slider)return GLDriverTarget.number(()->((Number)read.get().toJavaValue()).doubleValue(),v->write.accept(GLNodeValue.of(v)),slider.min()==null?-Double.MAX_VALUE:slider.min(),slider.max()==null?Double.MAX_VALUE:slider.max(),slider.integral());
        if(editor instanceof Editor.CheckBox)return GLDriverTarget.toggle(()->Boolean.TRUE.equals(read.get().toJavaValue())?1:0,v->write.accept(GLNodeValue.of(v!=0)));
        if(editor instanceof Editor.Toggle)return GLDriverTarget.toggle(()->((Number)read.get().toJavaValue()).doubleValue(),v->write.accept(GLNodeValue.of(v)));
        if(editor instanceof Editor.Trigger)return GLDriverTarget.action(spec.action());
        if(editor instanceof Editor.ComboBox<?> combo)return choice(combo,read,write);
        return null;
    }
    private static <T> GLDriverTarget choice(Editor.ComboBox<T> combo,java.util.function.Supplier<GLNodeValue> read,java.util.function.Consumer<GLNodeValue> write){
        return GLDriverTarget.choice(()->{String id=String.valueOf(read.get().toJavaValue());for(int i=0;i<combo.items().size();i++)if(combo.id().apply(combo.items().get(i)).equals(id))return i;return 0;},
            value->write.accept(GLNodeValue.of(combo.id().apply(combo.items().get((int)value)))),()->combo.items().size());
    }
    boolean blocked(Address a){
        var spec=spec(a);var graph=owner.driverGraphs().get(a.asset());
        return spec==null||graph==null||owner.driverControlled(a.asset(),a.node(),a.property())||spec.port()!=null&&graph.connections().stream().anyMatch(c->c.input().equals(new GLNodeEndpoint(a.node(),spec.port())));
    }
    void learn(Address address,GLParent parent){
        if(!beginLearn(address))return;
        var panel=new GLContainer(){
            final GLLabel text=new GLLabel(AppText.text("driver.learnHint"));final GLButton cancel=new GLButton(AppText.text("cancel"));
            {addGL(text);addGL(cancel);cancel.addActionListener(e->cancelLearn());}
            protected void resized(float w,float h){text.setBounds(16,12,Math.max(0,w-32),60);cancel.setBounds(Math.max(0,w-130),h-40,114,28);}
            protected void record(com.vingame.glswing.rendering.GLContext2D c){}
        };
        learnDialog=new GLDialog(AppText.text("driver.learn"),panel);var opened=learnDialog;
        opened.setDecoration(GLDialog.Decoration.THEMED);opened.setSize(580,140);opened.closedFuture().thenRun(()->{if(learnDialog==opened){learnDialog=null;learning=null;refresh();}});opened.show(parent);
    }
    boolean beginLearn(Address address){var target=target(address);if(target==null)return false;cancelLearn();learning=address;learningKind=target.kind();refresh();return true;}
    private void cancelLearn(){learning=null;if(learnDialog!=null){var dialog=learnDialog;learnDialog=null;dialog.close();}refresh();}
    void assign(Address a,MidiDriverBinding binding){
        owner.driverConfigure(a.asset(),a.node(),MidiDriverBinding.key(a.property()),binding==null?null:binding.value());
        runtime.remove(a);refresh();
    }
    DriverBinding driverBinding(Address a){if(a==null)return null;var n=node(a);var value=n==null?null:n.properties().get(MidiDriverBinding.key(a.property()));return value==null?null:DriverBinding.read(value);}
    void assignDriver(Address a,DriverBinding binding){owner.driverConfigure(a.asset(),a.node(),MidiDriverBinding.key(a.property()),binding==null?null:binding.value());runtime.remove(a);refresh();}
    private final Set<GLDialog> settings=new HashSet<>();
    void showSettings(Address a,GLParent parent){
        if(target(a)==null)return;
        var b=driverBinding(a);
        var panel=new DriverSettingsPanel(b==null?null:b.value(),target(a),value->assignDriver(a,DriverBinding.read(value)),continuous(spec(a)),DriverChoices.of(spec(a).editor()));
        panel.documentDefaults(owner.controlInterpolation);panel.inlineActions(false);
        var body=new GLContainer(){
            final GLScrollPane scroll=new GLScrollPane(panel);
            final GLButton save=new GLButton(AppText.text("save")),cancel=new GLButton(AppText.text("cancel"));
            {addGL(scroll);addGL(save);addGL(cancel);}
            protected void resized(float w,float h){scroll.setBounds(0,0,w,Math.max(0,h-54));cancel.setBounds(w-244,h-42,108,30);save.setBounds(w-124,h-42,108,30);}
            protected void record(com.vingame.glswing.rendering.GLContext2D c){}
        };
        var dialog=new GLDialog(AppText.text(b==null?"driver.add":"driver.manage"),body);
        body.save.addActionListener(e->{if(panel.apply())dialog.close();});body.cancel.addActionListener(e->dialog.close());
        settings.add(dialog);dialog.closedFuture().thenRun(()->{panel.close();settings.remove(dialog);});
        dialog.setDecoration(GLDialog.Decoration.THEMED);dialog.setSize(620,780);dialog.show(parent);
    }
    void flush(){
        if(closed){pending.clear();return;}
        var events=new ArrayList<MidiDriverInput.Event>(pending);pending.clear();
        for(var event:events){
            if(learning!=null&&(event.type()==0xb0||event.on()&&learningKind!=GLDriverTarget.Kind.NUMBER)){
                var a=learning;var spec=spec(a);if(spec==null){cancelLearn();continue;}Editor editor=spec.editor();if(editor instanceof UnitSlider u)editor=u.spec();
                double current=target(a).read();
                double min=editor instanceof Editor.Slider s&&s.min()!=null?s.min():Math.min(0,current),max=editor instanceof Editor.Slider s&&s.max()!=null?s.max():Math.max(1,current);
                if(min>max){if(editor instanceof Editor.Slider s&&s.min()!=null)max=min;else min=max;}
                String name=MidiDevices.current().stream().filter(d->d.id().equals(event.device())).map(MidiDevices.Device::name).findFirst().orElse("MIDI");
                assign(a,new MidiDriverBinding(event.device(),name,event.channel(),event.number(),event.type()==0xb0,new GLDriverMapping(min,max,false,false,false),false,64));cancelLearn();
                // The learning gesture assigns only; it does not unexpectedly change a parameter.
                continue;
            }
            batchDriverWrites(() -> applyMidiEvent(event));
        }
    }

    private void applyMidiEvent(MidiDriverInput.Event event) {
        for(var entry:bindings().entrySet()){
            var a=entry.getKey();var b=entry.getValue();if(!b.enabled()||!b.device().equals(event.device())||hasLiveRoute(a,b))continue;
            var rt=runtime.compute(a,(key,old)->old!=null&&old.binding.equals(b)?old:new Runtime(b,new DriverRuntime()));
            var target=target(a);if(target==null)continue;
            if(event.message()==255){rt.state.reset();if(b.hold()&&target.kind()==GLDriverTarget.Kind.TOGGLE&&!blocked(a))target.set(0);continue;}
            if(event.channel()!=b.channel()||event.number()!=b.number())continue;
            if(blocked(a)){rt.state.reset();continue;}
            if(b.cc()&&event.type()==0xb0)rt.state.accept(b,event.value(),target,DriverChoices.of(spec(a).editor()));
            else if(!b.cc()){
                if(b.controls().mode()==DriverControlSettings.Mode.LEGACY_NOTE){
                    if(event.on()){if(b.hold()&&target.kind()==GLDriverTarget.Kind.TOGGLE)target.set(1);else target.pulse();}
                    else if(event.off()&&b.hold()&&target.kind()==GLDriverTarget.Kind.TOGGLE)target.set(0);
                }else if(event.on()||event.off())rt.state.accept(b,event.off()?0:event.value(),target,DriverChoices.of(spec(a).editor()));
            }
        }
    }
    Map<Address,MidiDriverBinding> bindings(){
        var result=new LinkedHashMap<Address,MidiDriverBinding>();
        owner.driverGraphs().forEach((asset,graph)->graph.nodes().forEach(node->node.properties().forEach((key,value)->{
            if(key.startsWith(GLDriverTarget.PROPERTY_PREFIX)&&!OscDriverBinding.isOsc(value))result.put(new Address(asset,node.id(),MidiDriverBinding.property(key)),MidiDriverBinding.read(value));
        })));return result;
    }
    void refresh(){
        if(closed)return;
        osc.refresh();var bindings=bindings();runtime.entrySet().removeIf(e->!e.getValue().binding().equals(bindings.get(e.getKey())));
        var nextSuspended=bindings.keySet().stream().filter(this::blocked).collect(java.util.stream.Collectors.toSet());
        for(var entry:runtime.entrySet())if(nextSuspended.contains(entry.getKey())||suspended.contains(entry.getKey())){entry.getValue().state.reset();}
        suspended=Set.copyOf(nextSuspended);
        MidiDriverInput.request(this,bindings.values().stream().filter(MidiDriverBinding::enabled).map(MidiDriverBinding::device).collect(java.util.stream.Collectors.toSet()),learning!=null);refreshIndicators();
    }
    private void refreshIndicators(){controls.removeIf(ref->{var c=ref.get();if(c==null)return true;var a=addresses.get(c);c.setDriverIndicator(a!=null&&driverBinding(a)!=null&&driverBinding(a).enabled(),"easyknack.signal.MIDI");return false;});}
    boolean isExternal(String asset,GLNodeId id,String property){var value=external.get(new Address(asset,id,property));var node=owner.driverGraphs().getOrDefault(asset,empty()).findNode(id).orElse(null);return value!=null&&node!=null&&value.equals(node.properties().get(property));}
    void manualEdit(String asset,GLNodeId node,String property){external.remove(new Address(asset,node,property));}
    void manualGraphChange(GLNodeGraphSnapshot before,GLNodeGraphSnapshot after){
        var graphs=owner.driverGraphs();external.keySet().removeIf(a->{
            var graph=graphs.get(a.asset());if(graph==null||!graph.graphId().equals(after.graphId()))return false;
            var old=before.findNode(a.node()).orElse(null);var next=after.findNode(a.node()).orElse(null);
            return old!=null&&next!=null&&(!Objects.equals(old.properties().get(a.property()),next.properties().get(a.property()))||old.isPropertyAutomatic(a.property())!=next.isPropertyAutomatic(a.property()));
        });
    }
    private void restoreExternal(){
        if(restoring||closed)return;restoring=true;
        try{for(var entry:List.copyOf(external.entrySet()))if(spec(entry.getKey())!=null&&node(entry.getKey())!=null){var a=entry.getKey();owner.driverWrite(a.asset(),a.node(),a.property(),entry.getValue());}}
        finally{restoring=false;}
    }
    void documentChanged(){liveRouting=new LiveRouting(List.of(),null,null);displayValues.clear();for(var dialog:List.copyOf(settings))dialog.close();osc.reset();external.clear();runtime.clear();pending.clear();cancelLearn();refresh();}
    @Override public void close(){closed=true;configurationWorker.shutdownNow();displayTimer.stop();liveRouting=new LiveRouting(List.of(),null,null);displayValues.clear();try{liveMidi.close();}catch(Exception ignored){}for(var dialog:List.copyOf(settings))dialog.close();osc.close();timer.stop();cancelLearn();owner.history().removeListener(historyListener);owners.remove(owner.history());MidiDriverInput.release(this);try{subscription.close();}catch(Exception ignored){}}
}
