package com.vin.easyknack.ui;

import com.vin.easyknack.audio.OscInput;
import com.vingame.glswing.component.*;
import com.vingame.glswing.node.model.GLNodeValue;
import com.vingame.glswing.ui.*;
import java.util.*;

/** OSC transport adapter for the existing document parameter targets/history overlay. */
final class OscDrivers implements AutoCloseable {
    private record Runtime(OscDriverBinding binding,GLDriverMapping.Pickup pickup,boolean[] high) { }
    private final MidiDrivers targets;
    private final WorkspaceController owner;
    private final Map<OscInput.Endpoint,OscInput.Subscription> subscriptions=new HashMap<>();
    private final Map<MidiDrivers.Address,Runtime> runtime=new HashMap<>();
    private Map<MidiDrivers.Address,OscDriverBinding> bindings=Map.of();
    final OscMonitor monitor=new OscMonitor();
    private OscInput.Endpoint monitoring;
    private GLDialog dialog;
    private final Set<GLDialog> settings=new HashSet<>();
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
        if(monitoring!=null)required.add(monitoring);
        for(var endpoint:List.copyOf(subscriptions.keySet()))if(!required.contains(endpoint))subscriptions.remove(endpoint).close();
        for(var endpoint:required)subscriptions.computeIfAbsent(endpoint,e->OscInput.subscribe(e,this::accept));
    }
    void accept(OscInput.Event event){
        if(event.endpoint().equals(monitoring))monitor.accept(event);
        for(var entry:List.copyOf(bindings.entrySet())){
            var a=entry.getKey();var b=entry.getValue();if(!b.matches(event))continue;
            var value=OscDriverBinding.number(event.message().arguments().get(b.argument()));if(value==null)continue;
            if(targets.blocked(a)){runtime.remove(a);continue;}
            var target=targets.target(a);if(target==null)continue;
            var rt=runtime.compute(a,(key,old)->old!=null&&old.binding().equals(b)?old:new Runtime(b,new GLDriverMapping.Pickup(),new boolean[1]));
            double t=b.normalized(value);
            switch(target.kind()){
                case NUMBER -> {if(b.direct())target.set(value);else if(rt.pickup().accepts(b.mapping(),t,target.read())){target.set(b.mapping().map(t));rt.pickup().output(target.read());}}
                case CHOICE -> {if(b.direct())target.set(value);else target.normalized(b.mapping().reversed()?1-t:t);}
                case TOGGLE, ACTION -> {
                    boolean high=t>=b.threshold();
                    if(target.kind()==GLDriverTarget.Kind.TOGGLE&&!b.toggle())target.set(high?1:0);
                    else if(high&&!rt.high()[0])target.pulse();
                    rt.high()[0]=high;
                }
            }
        }
    }
    void monitor(OscInput.Endpoint endpoint){if(endpoint!=null&&!endpoint.equals(monitoring))monitor.clear();monitoring=endpoint;refresh();var subscription=subscriptions.get(endpoint);if(subscription!=null)subscription.retry();}
    String status(){if(monitoring==null)return AppText.text("osc.stopped");var sub=subscriptions.get(monitoring);return sub==null?"":sub.error().isEmpty()?AppText.format("osc.listening",monitoring.host(),monitoring.port(),sub.dropped()):AppText.format("osc.error",sub.error());}
    List<MidiDrivers.Address> availableTargets(){
        var result=new ArrayList<MidiDrivers.Address>();String asset=owner.driverCurrentAsset();
        var graph=owner.workspace().currentGraph().snapshot();
        for(var node:graph.nodes())for(var property:node.properties().keySet()){
            var a=new MidiDrivers.Address(asset,node.id(),property);if(targets.target(a)!=null)result.add(a);
        }
        return result;
    }
    String label(MidiDrivers.Address a){
        var node=targets.node(a);if(node==null)return "?";
        var definition=com.vin.easyknack.nodes.NodeRegistry.find(node.typeId()).orElse(null);
        String title=definition==null?node.typeId().toString():definition.title(),property=a.property();
        if(definition!=null)property=definition.layout(new com.vin.easyknack.nodes.NodeState(node.properties())).rows().stream().filter(r->r.id().equals(a.property())).map(r->r.label()).findFirst().orElse(property);
        return title+" · "+a.node().toString().substring(0,8)+" · "+property;
    }
    String currentValue(MidiDrivers.Address a){var n=targets.node(a);var value=n==null?null:n.properties().get(a.property());return value==null?"—":String.valueOf(value.toJavaValue());}
    void show(GLParent parent,MidiDrivers.Address selected){
        if(dialog!=null)dialog.close();
        var panel=new OscMonitorPanel(this,selected);var opened=new GLDialog(AppText.text("osc.monitor"),panel);dialog=opened;
        opened.setDecoration(GLDialog.Decoration.THEMED);opened.setSize(1000,720);
        opened.closedFuture().thenRun(()->{panel.close();if(dialog==opened)dialog=null;});opened.show(parent);
    }
    void configure(MidiDrivers.Address a,OscMonitor.Row row,GLParent parent){
        if(targets.target(a)==null)throw new IllegalArgumentException(AppText.text("osc.targetMissing"));
        var b=binding(a);
        if(row!=null||b==null){var target=targets.target(a);double current=target.read();double min=target.minimum(),max=target.maximum();
            if(!Double.isFinite(min)||min==-Double.MAX_VALUE)min=Math.min(0,current);if(!Double.isFinite(max)||max==Double.MAX_VALUE)max=Math.max(1,current);
            var endpoint=row==null?(monitoring==null?new OscInput.Endpoint("127.0.0.1",9000):monitoring):row.key.endpoint();
            b=new OscDriverBinding(endpoint,row==null?"":row.key.sender(),row==null?"/value":row.key.address(),row==null?0:row.key.argument(),0,1,false,true,new GLDriverMapping(min,max,false,false,false),.5,false,null);
        }
        var panel=new OscDriverSettingsPanel(b,targets.target(a),value->assign(a,OscDriverBinding.read(value)),MidiDrivers.continuous(targets.spec(a)),row);
        var opened=new GLDialog(AppText.text("osc.configure"),new GLScrollPane(panel));settings.add(opened);opened.closedFuture().thenRun(()->settings.remove(opened));opened.setDecoration(GLDialog.Decoration.THEMED);opened.setSize(600,740);opened.show(parent);
    }
    void reset(){runtime.clear();monitor.clear();if(dialog!=null)dialog.close();for(var s:List.copyOf(settings))s.close();monitoring=null;refresh();}
    public void close(){if(dialog!=null)dialog.close();for(var s:List.copyOf(settings))s.close();subscriptions.values().forEach(OscInput.Subscription::close);subscriptions.clear();runtime.clear();}
}
