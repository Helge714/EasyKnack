package com.vin.easyknack.ui;

import java.util.*;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.composite.*;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.model.*;

/** Fold generated identity input adapters before expansion, preserving public bindings. */
final class UngroupUnits {
    static GLNodeGraphAsset simplify(GLNodeGraphAsset configured,GLGraphNode instance,
            GLNodeGraphAsset authored,GLCompositeGraphRegistry registry){
        var d=configured.compositeDescriptor();var nodes=new LinkedHashMap<>(configured.graph().nodesById());
        // Resolve this instance first: another instance may require a different conversion.
        for(var property:d.properties())for(var mapping:d.propertyMappings())if(mapping.publicPropertyId().equals(property.id())){
            var node=nodes.get(mapping.internalNodeId());var value=mapping.mappedValue(instance.properties().getOrDefault(property.id(),property.defaultValue()));
            if(node!=null&&value!=null)nodes.put(node.id(),node.withExplicitProperty(mapping.internalPropertyId(),value));
        }
        var wires=new ArrayList<>(configured.graph().connections());
        var replacements=new HashMap<GLNodeId,GLNodeEndpoint>();
        var valueProperties=new HashMap<GLNodeId,String>();
        for(var port:d.portMappings())if(port.publicPort().direction()==GLPortDirection.INPUT)for(var input:port.internalEndpoints()){
            var adapter=nodes.get(input.nodeId());
            if(adapter==null||authored.graph().findNode(adapter.id()).isPresent()||!adapter.typeId().equals(new UnitConverterNode().registration().id()))continue;
            var state=new NodeState(adapter.properties());
            if(!state.text("from","factor").equals(state.text("to","percent"))||!state.text("rate","auto").equals("auto"))continue;
            if(state.values().get(MidiDriverBinding.key("value")) instanceof GLNodeValue.MapValue driver&&(driver.values().containsKey("device")||OscDriverBinding.isOsc(driver)))continue;
            var outputs=wires.stream().filter(w->w.output().equals(new GLNodeEndpoint(adapter.id(),"out"))).toList();
            if(outputs.size()!=1)continue;
            var target=outputs.get(0).input();var node=nodes.get(target.nodeId());if(node==null)continue;
            String property=target.portId();double value=state.number("value",0);boolean discrete=state.flag(ControlMetadata.DISCRETE,false);
            var nested=registry.findComposite(node.typeId()).orElse(null);
            if(nested!=null){
                var inner=nested.portMappings().stream().filter(p->p.publicPort().id().equals(target.portId())).findFirst().orElse(null);
                if(inner==null||discrete||!GroupUnits.base(registry,nested,inner).id().equals(state.text("from","factor")))continue;
                property=GroupUnits.key(target.portId());
            }else{
                var definition=NodeRegistry.find(node.typeId()).orElse(null);if(definition==null)continue;
                var row=definition.layout(new NodeState(node.properties())).rows().stream().filter(r->r.id().equals(target.portId())).findFirst().orElse(null);
                if(row==null)continue;
                var slider=row.editor() instanceof UnitSlider unit?unit.spec():row.editor() instanceof Editor.Slider s?s:null;
                if(row.formats()!=null&&!row.formats().stored().id().equals(state.text("from","factor")))continue;
                if(slider==null){
                    if(row.editor()!=null||value!=0||discrete)continue;
                    property=null; // Editor-free numeric inputs already fall back to silence.
                }else{
                    if(discrete!=(new NodeState(node.properties()).flag(ControlMetadata.DISCRETE,false)||!slider.continuousChanges()))continue;
                    if(slider.min()!=null&&value<slider.min()||slider.max()!=null&&value>slider.max()||slider.integral()&&value!=Math.rint(value))continue;
                }
            }
            if(property!=null&&node.properties().get(MidiDriverBinding.key(property)) instanceof GLNodeValue.MapValue driver&&(driver.values().containsKey("device")||OscDriverBinding.isOsc(driver)))continue;
            if(property!=null)nodes.put(node.id(),node.withExplicitProperty(property,GLNodeValue.of(value)));
            var incoming=wires.stream().filter(w->w.input().equals(input)).toList();
            wires.removeIf(w->w.output().nodeId().equals(adapter.id())||w.input().nodeId().equals(adapter.id()));
            for(var wire:incoming)wires.add(new GLGraphConnection(wire.id(),wire.output(),target));
            replacements.put(adapter.id(),target);valueProperties.put(adapter.id(),property);nodes.remove(adapter.id());
        }
        if(replacements.isEmpty())return configured;
        var ports=d.portMappings().stream().map(p->p.withEndpoints(p.internalEndpoints().stream().map(e->replacements.getOrDefault(e.nodeId(),e)).toList())).toList();
        var mappings=new ArrayList<GLCompositePropertyMapping>();
        for(var mapping:d.propertyMappings()){
            var target=replacements.get(mapping.internalNodeId());
            if(target==null)mappings.add(mapping);
            else if(mapping.internalPropertyId().equals("value")&&valueProperties.get(mapping.internalNodeId())!=null)mappings.add(new GLCompositePropertyMapping(mapping.publicPropertyId(),target.nodeId(),valueProperties.get(mapping.internalNodeId()),mapping.values()));
        }
        var descriptor=new GLCompositeNodeDescriptor(d.nodeTypeId(),d.assetId(),d.minimumAssetVersion(),ports,d.properties(),mappings);
        return new GLNodeGraphAsset(configured.id(),configured.version(),configured.kind(),new GLNodeGraphSnapshot(configured.graph().graphId(),configured.graph().revision(),List.copyOf(nodes.values()),wires),configured.viewState(),configured.metadata(),descriptor);
    }
}
