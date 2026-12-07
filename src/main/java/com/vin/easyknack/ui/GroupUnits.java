package com.vin.easyknack.ui;
import java.util.*;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.composite.*;
import com.vingame.glswing.node.document.GLNodeGraphAsset;
import com.vingame.glswing.node.model.*;

/** Application unit policy stored in otherwise generic composite editor options. */
final class GroupUnits {
    static final String BASE="easyknack.unit.base", INITIAL="easyknack.unit.initial", ALLOWED="easyknack.unit.allowed", PREFIX="easyknack.input.";
    static String key(String port){return PREFIX+HexFormat.of().formatHex(port.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
    static String unitKey(String port){return key(port)+".unit";}
    static UnitFormat target(GLCompositeGraphRegistry registry,GLCompositeNodeDescriptor descriptor,GLCompositePortMapping port){
        return target(registry,descriptor,port,new HashSet<>());
    }
    /** A null source means the producer has no established numeric unit. */
    private static UnitFormat outputSource(GLCompositeGraphRegistry registry,GLCompositeNodeDescriptor descriptor,GLCompositePortMapping port){
        return outputSource(registry,descriptor,port,new HashSet<>());
    }
    private static UnitFormat outputSource(GLCompositeGraphRegistry registry,GLCompositeNodeDescriptor descriptor,GLCompositePortMapping port,Set<String> path){
        if(!port.isBound())return null;
        var asset=registry.findAsset(descriptor.assetId()).orElseThrow();
        var endpoint=port.internalEndpoint();
        if(GLCompositeForwarding.isInput(endpoint)){
            return descriptor.portMappings().stream()
                .filter(p->p.publicPort().id().equals(endpoint.portId()))
                .findFirst().map(p->base(registry,descriptor,p)).orElse(null);
        }
        return outputSource(registry,asset,endpoint,path);
    }
    private static UnitFormat outputSource(GLCompositeGraphRegistry registry,GLNodeGraphAsset asset,GLNodeEndpoint endpoint,Set<String> path){
        if(!path.add(asset.id()+"/"+endpoint))return null;
        var node=asset.graph().findNode(endpoint.nodeId()).orElse(null);
        if(node==null)return null;
        var nested=registry.findComposite(node.typeId()).orElse(null);
        if(nested!=null){
            var inner=nested.portMappings().stream()
                .filter(p->p.publicPort().id().equals(endpoint.portId())).findFirst().orElse(null);
            if(inner==null)return null;
            var source=outputSource(registry,nested,inner,path);
            if(source==null&&!inner.presentation().editorOptions().containsKey(BASE))return null;
            var declared=declaredBase(inner,source);
            return selected(node,inner,declared);
        }
        var definition=NodeRegistry.find(node.typeId()).orElse(null);
        if(definition instanceof ValueAverageNode && Set.of("out","deviation","minimum","maximum").contains(endpoint.portId())){
            var input=new GLNodeEndpoint(node.id(),ValueAverageNode.IN.value());
            return asset.graph().connections().stream().filter(w->w.input().equals(input)).findFirst()
                .map(w->outputSource(registry,asset,w.output(),path)).orElse(null);
        }
        return definition==null?null:definition.layout(new NodeState(node.properties())).rows().stream()
            .filter(r->r.id().equals(endpoint.portId())&&r.formats()!=null)
            .map(NodeBuilder.Row::unit).findFirst().orElse(null);
    }
    /** Unformatted numeric endpoints use the group's declared base without implicit conversion. */
    static UnitFormat targetOrBase(GLCompositeGraphRegistry registry,GLCompositeNodeDescriptor d,GLCompositePortMapping p,UnitFormat base){
        if(!p.isBound())return base;
        if(GLCompositeForwarding.isInput(p.internalEndpoint()))return target(registry,d,p);
        var node=registry.findAsset(d.assetId()).orElseThrow().graph().findNode(p.internalEndpoint().nodeId()).orElse(null);
        if(node==null)return base;
        if(registry.findComposite(node.typeId()).isPresent())return target(registry,d,p);
        var definition=NodeRegistry.find(node.typeId()).orElse(null);if(definition==null)return base;
        return definition.layout(new NodeState(node.properties())).rows().stream().filter(r->r.id().equals(p.internalEndpoint().portId())&&r.formats()!=null&&r.formats().stored()!=UnitFormat.NONE).map(r->r.unit()).findFirst().orElse(base);
    }
    private static UnitFormat target(GLCompositeGraphRegistry registry,GLCompositeNodeDescriptor descriptor,GLCompositePortMapping port,Set<String> visited){
        if(!port.isBound()||!visited.add(descriptor.assetId()))return UnitFormat.NONE;
        var asset=registry.findAsset(descriptor.assetId()).orElseThrow();
        var stored=asset.compositeDescriptor().portMappings().stream().filter(p->p.publicPort().id().equals(port.publicPort().id())).findFirst().orElse(port);
        if(GLCompositeForwarding.isInput(stored.internalEndpoint())){
            var input=asset.compositeDescriptor().portMappings().stream().filter(p->p.publicPort().id().equals(stored.internalEndpoint().portId())).findFirst().orElse(null);
            return input==null?UnitFormat.FACTOR:base(registry,asset.compositeDescriptor(),input);
        }
        var node=asset.graph().findNode(port.internalEndpoint().nodeId()).orElse(null);
        if(node==null)return UnitFormat.NONE;
        var nested=registry.findComposite(node.typeId()).orElse(null);
        if(nested!=null){
            var inner=nested.portMappings().stream().filter(p->p.publicPort().id().equals(port.internalEndpoint().portId())).findFirst().orElse(null);
            if(inner==null)return UnitFormat.NONE;
            var options=new NodeState(inner.presentation().editorOptions());
            var base=inner.presentation().editorOptions().containsKey(BASE)?UnitFormat.fromId(options.text(BASE,"factor")):target(registry,nested,inner,visited);
            return selected(node,inner,base);
        }
        return NodeRegistry.find(node.typeId()).map(def->def.layout(new NodeState(node.properties())).rows().stream()
            .filter(r->r.id().equals(port.internalEndpoint().portId())&&r.formats()!=null)
            .map(r->r.unit()).findFirst().orElse(UnitFormat.NONE)).orElse(UnitFormat.NONE);
    }
    /** Socket-only extracted inputs retain the internal editor fallback when a wire is cut. */
    static double inputDefault(GLCompositeGraphRegistry registry,GLCompositeNodeDescriptor descriptor,GLCompositePortMapping port){
        return inputDefault(registry,descriptor,port,new HashSet<>());
    }
    private static double inputDefault(GLCompositeGraphRegistry registry,GLCompositeNodeDescriptor descriptor,GLCompositePortMapping port,Set<String> path){
        var explicit=port.presentation().editorOptions().get("default");
        if(explicit!=null)return new NodeState(port.presentation().editorOptions()).number("default",0);
        if(!port.isBound()||!path.add(descriptor.assetId()+"/"+port.publicPort().id()))return 0;
        var node=registry.findAsset(descriptor.assetId()).orElseThrow().graph().findNode(port.internalEndpoint().nodeId()).orElse(null);
        if(node==null)return 0;
        var nested=registry.findComposite(node.typeId()).orElse(null);
        if(nested!=null){
            var inner=nested.portMappings().stream().filter(p->p.publicPort().id().equals(port.internalEndpoint().portId())).findFirst().orElse(null);
            if(inner==null)return 0;
            return new NodeState(node.properties()).number(key(inner.publicPort().id()),inputDefault(registry,nested,inner,path));
        }
        var definition=NodeRegistry.find(node.typeId()).orElse(null);
        if(definition==null)return 0;
        var row=definition.layout(new NodeState(node.properties())).rows().stream().filter(r->r.id().equals(port.internalEndpoint().portId())).findFirst().orElse(null);
        if(row==null)return 0;
        var value=node.properties().get(row.id());
        if(value==null&&row.editor()!=null)value=row.editor().defaultValue();
        if(value==null)return 0;
        Object raw=value.toJavaValue();double number=raw instanceof Number n?n.doubleValue():Boolean.TRUE.equals(raw)?1:0;
        return row.formats()==null?number:row.formats().stored().convert(number,base(registry,descriptor,port));
    }
    static boolean numeric(GLCompositePortMapping port){
        return java.util.Set.of(PortDataType.SIGNAL.id(),SignalCategory.VALUE.valueTypeId()).contains(port.publicPort().valueTypeId());
    }
    static UnitFormat base(GLCompositeGraphRegistry registry,GLCompositeNodeDescriptor descriptor,GLCompositePortMapping port){
        if(GroupInputSettings.checkbox(port))return UnitFormat.FACTOR;
        if(port.presentation().editorOptions().containsKey(BASE))return declaredBase(port,UnitFormat.NONE);
        if(port.publicPort().direction()==GLPortDirection.OUTPUT)
            return Objects.requireNonNullElse(outputSource(registry,descriptor,port),UnitFormat.NONE);
        return target(registry,descriptor,port);
    }
    private static UnitFormat declaredBase(GLCompositePortMapping port,UnitFormat fallback){
        var stored=port.presentation().editorOptions().get(BASE);
        return stored==null?fallback:UnitFormat.fromId((String)stored.toJavaValue());
    }
    static List<UnitFormat> allowed(GLCompositePortMapping port,UnitFormat base){
        var raw=port.presentation().editorOptions().get(ALLOWED);
        if(!(raw instanceof GLNodeValue.ListValue list))return numeric(port)?base.compatible():List.of(base);
        var values=list.values().stream().map(v->UnitFormat.fromId((String)v.toJavaValue())).distinct().toList();
        if(values.isEmpty()||values.stream().anyMatch(v->!base.compatible(v)))throw new IllegalArgumentException(com.vin.easyknack.i18n.AppText.literal("Incompatible group units"));
        return values;
    }
    static UnitFormat selected(GLGraphNode node,GLCompositePortMapping port,UnitFormat base){
        var initial=initial(port,base);
        var selected=UnitFormat.fromId(new NodeState(node.properties()).text(unitKey(port.publicPort().id()),initial.id()));
        return allowed(port,base).contains(selected)?selected:initial;
    }
    static UnitFormat initial(GLCompositePortMapping port,UnitFormat base){
        var units=allowed(port,base);var chosen=UnitFormat.fromId(new NodeState(port.presentation().editorOptions()).text(INITIAL,base.id()));
        return units.contains(chosen)?chosen:units.get(0);
    }
}
