package com.vin.easyknack.ui;

import java.util.*;
import com.vin.easyknack.BuildInfo;
import com.vin.easyknack.nodes.NodeRegistry;
import com.vin.easyknack.plugins.PluginManager;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.model.*;

/** Portable dependency descriptions; missing processors remain non-executable placeholders. */
final class DocumentCompatibility {
    private static final String CURRENT_VERSION=BuildInfo.application().version();
    static final String VERSION="easyknack.application-version",PLUGINS="easyknack.plugin-requirements";
    private static String base(String type){int at=type.indexOf(".variant.");return at<0?type:type.substring(0,at);}
    private static Map<String,GLNodeValue> map(GLNodeValue value){return value instanceof GLNodeValue.MapValue m?m.values():Map.of();}
    private static String text(Map<String,GLNodeValue> map,String key){return map.get(key) instanceof GLNodeValue.TextValue t?t.value():"";}
    static GLNodeGraphDocument stamp(GLNodeGraphDocument document,GLNodeTypeRegistry types){return stamp(document,types,PluginManager.current().requirements());}
    static GLNodeGraphDocument stamp(GLNodeGraphDocument document,GLNodeTypeRegistry types,Map<String,PluginManager.Requirement> active){
        var metadata=new LinkedHashMap<>(document.root().metadata());
        var old=map(metadata.get(PLUGINS));var saved=new LinkedHashMap<String,GLNodeValue>();
        for(var asset:NodeDocuments.assets(document))for(var node:asset.graph().nodes()){
            if(old.containsKey(node.typeId())&&NodeRegistry.find(node.typeId()).isEmpty()){saved.put(node.typeId(),old.get(node.typeId()));continue;}
            var dependency=active.get(base(node.typeId()));
            if(dependency==null){if(old.containsKey(node.typeId()))saved.put(node.typeId(),old.get(node.typeId()));continue;}
            var type=types.find(node.typeId()).orElse(null);if(type==null)continue;
            var ports=type.ports().stream().map(p->Map.of("id",p.id(),"direction",p.direction().name(),"type",p.valueTypeId(),"timing",p.timing().name(),"required",p.required(),"maximum",p.maximumConnections())).toList();
            saved.put(node.typeId(),GLNodeValue.of(Map.of("id",dependency.id(),"version",dependency.version(),"name",dependency.name(),"ports",ports)));
        }
        metadata.put(VERSION,GLNodeValue.of(CURRENT_VERSION));
        if(saved.isEmpty())metadata.remove(PLUGINS);else metadata.put(PLUGINS,GLNodeValue.of(saved));
        var root=document.root();return new GLNodeGraphDocument(new GLNodeGraphAsset(root.id(),root.version(),root.kind(),root.graph(),root.viewState(),metadata,root.compositeDescriptor()),document.embeddedAssets(),document.externalAssets());
    }
    static List<String> warnings(GLNodeGraphDocument document){
        var result=new LinkedHashSet<String>();String version=text(document.root().metadata(),VERSION),current=CURRENT_VERSION;
        if(!version.isBlank()&&!version.equals("unknown")&&!current.equals("unknown")&&!compatible(version,current))result.add(AppText.format("document.compatibility.version",version,current));
        var requirements=map(document.root().metadata().get(PLUGINS));var active=PluginManager.current().requirements();
        var groups=new HashSet<String>();for(var asset:NodeDocuments.assets(document))if(asset.compositeDescriptor()!=null)groups.add(asset.compositeDescriptor().nodeTypeId());
        for(var asset:NodeDocuments.assets(document))for(var node:asset.graph().nodes()){
            if(groups.contains(node.typeId()))continue;
            var saved=map(requirements.get(node.typeId()));var loaded=active.get(base(node.typeId()));
            if(NodeRegistry.find(node.typeId()).isEmpty())result.add(saved.isEmpty()?AppText.format("document.compatibility.node",node.typeId()):AppText.format("document.compatibility.plugin",text(saved,"name"),text(saved,"id"),text(saved,"version")));
            else if(!saved.isEmpty()&&loaded!=null&&!loaded.version().equals(text(saved,"version")))result.add(AppText.format("document.compatibility.pluginVersion",text(saved,"name"),text(saved,"version"),loaded.version()));
        }
        return List.copyOf(result);
    }
    static Map<String,GLNodeValue> dependencies(GLNodeGraphDocument document){return map(document.root().metadata().get(PLUGINS));}
    static String pluginId(String type,Map<String,GLNodeValue> saved){
        var known=PluginManager.current().requirements().get(base(type));return known==null?text(map(saved.get(type)),"id"):known.id();
    }
    static String missingReason(String type,Map<String,GLNodeValue> saved){
        var known=PluginManager.current().requirements().get(base(type));var entry=map(saved.get(type));
        String name=known==null?text(entry,"name"):known.name(),id=known==null?text(entry,"id"):known.id();
        return AppText.format(PluginManager.current().isDisabled(id)?"plugins.disabledProcessor":"plugins.missingProcessor",name.isBlank()?type:name,id.isBlank()?type:id);
    }
    static GLNodeGraphDocument withDependencies(GLNodeGraphDocument document,Map<String,GLNodeValue> archive){
        var root=document.root();var metadata=new LinkedHashMap<>(root.metadata());var merged=new LinkedHashMap<>(archive);merged.putAll(dependencies(document));
        if(!merged.isEmpty())metadata.put(PLUGINS,GLNodeValue.of(merged));
        return new GLNodeGraphDocument(new GLNodeGraphAsset(root.id(),root.version(),root.kind(),root.graph(),root.viewState(),metadata,root.compositeDescriptor()),document.embeddedAssets(),document.externalAssets());
    }
    static boolean compatible(String saved,String current){
        String[] a=saved.split("[.\\-+]"),b=current.split("[.\\-+]");
        if(a.length<2||b.length<2)return saved.equals(current);
        if(!a[0].equals(b[0])||(a[0].equals("0")&&!a[1].equals(b[1])))return false;
        try{for(int i=0;i<Math.min(3,Math.min(a.length,b.length));i++){int compare=Integer.compare(Integer.parseInt(a[i]),Integer.parseInt(b[i]));if(compare!=0)return compare<0;}}
        catch(NumberFormatException invalid){return saved.equals(current);}
        return true;
    }
    static Set<GLNodeId> missing(GLNodeGraphDocument document){
        var groups=new HashSet<String>();for(var a:NodeDocuments.assets(document))if(a.compositeDescriptor()!=null)groups.add(a.compositeDescriptor().nodeTypeId());
        var missing=new HashSet<GLNodeId>();for(var a:NodeDocuments.assets(document))for(var n:a.graph().nodes())if(!groups.contains(n.typeId())&&NodeRegistry.find(n.typeId()).isEmpty())missing.add(n.id());return missing;
    }
    static void registerMissing(GLNodeGraphDocument document,GLNodeTypeRegistry types){
        var missing=missing(document);var saved=map(document.root().metadata().get(PLUGINS));
        var portsByType=new LinkedHashMap<String,LinkedHashMap<String,GLNodePortDescriptor>>();
        for(var asset:NodeDocuments.assets(document))for(var node:asset.graph().nodes())if(missing.contains(node.id())){
            var ports=portsByType.computeIfAbsent(node.typeId(),k->new LinkedHashMap<>());
            var description=map(saved.get(node.typeId()));
            if(description.get("ports") instanceof GLNodeValue.ListValue list)for(var value:list.values()){
                var p=map(value);String id=text(p,"id");
                var maximum=p.get("maximum") instanceof GLNodeValue.IntegerValue i?(int)i.value():Integer.MAX_VALUE;
                ports.put(id,new GLNodePortDescriptor(id,GLPortDirection.valueOf(text(p,"direction")),text(p,"type"),GLPortTiming.valueOf(text(p,"timing")),false,maximum));
            }
            for(var wire:asset.graph().connections()){
                GLNodeEndpoint own=wire.output().nodeId().equals(node.id())?wire.output():wire.input().nodeId().equals(node.id())?wire.input():null;if(own==null||ports.containsKey(own.portId()))continue;
                boolean input=own.equals(wire.input());var other=input?wire.output():wire.input();
                var peer=asset.graph().findNode(other.nodeId()).orElse(null);
                String type=peer==null?"easyknack.value.signal":types.find(peer.typeId()).flatMap(t->t.findPort(other.portId())).map(GLNodePortDescriptor::valueTypeId).orElse("easyknack.value.signal");
                ports.put(own.portId(),new GLNodePortDescriptor(own.portId(),input?GLPortDirection.INPUT:GLPortDirection.OUTPUT,type,GLPortTiming.CURRENT,false,Integer.MAX_VALUE));
            }
        }
        portsByType.forEach((id,ports)->{var descriptor=new GLNodeTypeDescriptor(id,List.copyOf(ports.values()));if(types.find(id).isEmpty())types.register(descriptor);else types.replace(descriptor);});
    }
}
