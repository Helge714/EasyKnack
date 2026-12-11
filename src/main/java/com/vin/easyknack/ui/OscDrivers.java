package com.vin.easyknack.ui;

import com.vin.easyknack.audio.OscInput;
import com.vingame.glswing.component.*;
import com.vingame.glswing.ui.*;
import java.util.*;

/** OSC transport adapter for the existing document parameter targets/history overlay. */
final class OscDrivers implements AutoCloseable {
    private record Runtime(OscDriverBinding binding,DriverRuntime state) { }
    private final MidiDrivers targets;
    private final WorkspaceController owner;
    private final Map<OscInput.Endpoint,OscInput.Subscription> subscriptions=new HashMap<>();
    private final Map<MidiDrivers.Address,Runtime> runtime=new HashMap<>();
    private Map<MidiDrivers.Address,OscDriverBinding> bindings=Map.of();
    final OscMonitor monitor=OscMonitor.shared();
    private GLDialog dialog;
    private final Map<OscInput.Endpoint,OscInput.Subscription> liveSubscriptions=new HashMap<>();
    Map<MidiDrivers.Address,OscDriverBinding> assignments(){return bindings;}
    OscDrivers(MidiDrivers targets,WorkspaceController owner){this.targets=targets;this.owner=owner;}
    OscDriverBinding binding(MidiDrivers.Address a){var n=targets.node(a);var value=n==null?null:n.properties().get(MidiDriverBinding.key(a.property()));return OscDriverBinding.isOsc(value)?OscDriverBinding.read(value):null;}
    void assign(MidiDrivers.Address a,OscDriverBinding binding){owner.driverConfigure(a.asset(),a.node(),MidiDriverBinding.key(a.property()),binding==null?null:binding.value());runtime.remove(a);targets.refresh();}
    void refresh(){
        var next=new LinkedHashMap<MidiDrivers.Address,OscDriverBinding>();
        owner.driverGraphs().forEach((asset,graph)->graph.nodes().forEach(n->n.properties().forEach((key,value)->{
            if(key.startsWith(GLDriverTarget.PROPERTY_PREFIX)&&OscDriverBinding.isOsc(value))next.put(new MidiDrivers.Address(asset,n.id(),MidiDriverBinding.property(key)),OscDriverBinding.read(value));
        })));
        bindings=next;runtime.keySet().retainAll(next.keySet());
        runtime.entrySet().removeIf(e->targets.blocked(e.getKey())||!e.getValue().binding().equals(next.get(e.getKey())));
        var required=new HashSet<OscInput.Endpoint>();next.values().stream().filter(OscDriverBinding::enabled).map(OscDriverBinding::endpoint).forEach(required::add);
        for(var endpoint:List.copyOf(subscriptions.keySet()))if(!required.contains(endpoint)){subscriptions.remove(endpoint).close();liveSubscriptions.remove(endpoint).close();}
        for(var endpoint:required)liveSubscriptions.computeIfAbsent(endpoint,e->OscInput.subscribeDriver(e,targets::receiveLiveOsc));
        for(var endpoint:required)subscriptions.computeIfAbsent(endpoint,e->{var subscription=OscInput.subscribe(e,this::accept);subscription.retry();return subscription;});
    }
    void accept(OscInput.Event event){
        monitor.accept(event);
        targets.batchDriverWrites(() -> apply(event));
    }
    private void apply(OscInput.Event event){
        for(var entry:List.copyOf(bindings.entrySet())){
            var a=entry.getKey();var b=entry.getValue();if(!b.matches(event)||targets.hasLiveRoute(a,b))continue;
            var value=OscDriverBinding.number(event.message().arguments().get(b.argument()));if(value==null)continue;
            if(targets.blocked(a)){runtime.remove(a);continue;}
            var target=targets.target(a);if(target==null)continue;
            var rt=runtime.compute(a,(key,old)->old!=null&&old.binding().equals(b)?old:new Runtime(b,new DriverRuntime()));
            rt.state().accept(b,value,target,DriverChoices.of(targets.spec(a).editor()));
        }
    }
    void show(GLParent parent,MidiDrivers.Address selected){
        if(dialog!=null)dialog.close();
        var panel=new OscMonitorPanel(this,selected);var opened=new GLDialog(AppText.text("osc.monitor"),panel);dialog=opened;
        opened.setDecoration(GLDialog.Decoration.THEMED);opened.setSize(1000,720);
        opened.closedFuture().thenRun(()->{panel.close();if(dialog==opened)dialog=null;});opened.show(parent);
    }
    void reset(){runtime.clear();if(dialog!=null)dialog.close();refresh();}
    public void close(){if(dialog!=null)dialog.close();subscriptions.values().forEach(OscInput.Subscription::close);subscriptions.clear();liveSubscriptions.values().forEach(OscInput.Subscription::close);liveSubscriptions.clear();runtime.clear();}
}
