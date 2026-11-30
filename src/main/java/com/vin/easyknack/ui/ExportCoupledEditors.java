package com.vin.easyknack.ui;

import java.util.*;
import java.nio.charset.StandardCharsets;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.composite.*;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.model.*;

/** Explicit configuration parameters and transient actions for copied standalone controls. */
final class ExportCoupledEditors {
    record Parameter(String property,String label,PropertyId id,Editor editor,GLCompositePortMapping port){}
    private record Leaf(List<GLNodeId> path,GLNodeId node,String property){}
    static List<Parameter> parameters(GLNodeGraphAsset asset,GLGraphNode instance,GLCompositeGraphRegistry groups){
        var result=new ArrayList<Parameter>();var d=asset.compositeDescriptor();
        for(var p:d.portMappings()){
            if(GroupEditorCopies.targets(p).isEmpty()||GroupInputs.choice(p))continue;
            if(!GroupVectorEditors.isVector(p)&&!p.presentation().inputEditorId().equals(GroupInputSettings.BUTTON)&&!GroupInputSettings.checkbox(p)&&!p.presentation().inputEditorId().equals(GLNodeInputEditorRegistry.SLIDER))
                throw new IllegalArgumentException(AppText.text("group.editor.exportUnsupported"));
            var options=new NodeState(p.presentation().editorOptions());String key=GroupUnits.key(p.publicPort().id());
            if(GroupVectorEditors.isVector(p)){
                var template=GroupVectorEditors.editor(p);var value=instance.properties().getOrDefault(key,template.defaultValue());template.validate(value);var parts=(List<?>)value.toJavaValue();
                var formats=template.formats();var editor=new VectorEditor(((Number)parts.get(0)).doubleValue(),((Number)parts.get(1)).doubleValue(),((Number)parts.get(2)).doubleValue(),new UnitFormats(formats.stored(),UnitFormat.fromId(parts.get(3).toString()),formats.choices()));
                result.add(new Parameter(key,p.publicPort().id(),new PropertyId("editor_"+result.size()),editor,p));continue;
            }
            double value=new NodeState(instance.properties()).number(key,options.number("default",0));Editor editor;
            if(p.presentation().inputEditorId().equals(GroupInputSettings.BUTTON))editor=new Editor.Trigger();
            else if(GroupInputSettings.checkbox(p))editor=new Editor.Toggle(value!=0);
            else if(p.presentation().inputEditorId().equals(GLNodeInputEditorRegistry.SLIDER)){
                var base=GroupUnits.base(groups,d,p);var selected=GroupUnits.selected(instance,p,base);
                editor=new Editor.Slider(value,options.flag("minimumEnabled",true)?options.number("minimum",0):null,options.flag("maximumEnabled",true)?options.number("maximum",1):null,
                    options.number("step",.01),options.text("numericType","float").equals("integer"),options.text("presentation","bar").equals("bar"),
                    new UnitFormats(base,selected,GroupUnits.allowed(p,base)),options.flag("continuous",true));
            }else throw new IllegalArgumentException(AppText.text("group.editor.exportUnsupported"));
            result.add(new Parameter(key,p.publicPort().id(),new PropertyId("editor_"+result.size()),editor,p));
        }
        return List.copyOf(result);
    }
    static List<Parameter> bind(List<Parameter> parameters,GLGraphNode instance,GLCompositeGraphRegistry groups,
            GLCompositeNodeDescriptor descriptor,GLCompositeFlattenResult flat,List<GLGraphNode> order,Map<GLNodeId,Map<Integer,String>> dynamic){
        var result=new ArrayList<Parameter>();var patched=new HashSet<String>();
        for(var parameter:parameters){
            if(parameter.editor() instanceof Editor.Trigger){
                var targets=new LinkedHashSet<String>();var leaves=new ArrayList<Leaf>();
                triggerLeaves(groups,descriptor,parameter.port(),List.of(instance.id()),leaves,new HashSet<>());
                for(var leaf:leaves){
                    boolean found=false;
                    for(int i=0;i<order.size();i++){
                        var node=order.get(i);var origin=flat.origins().get(node.id());
                        if(matches(origin,leaf)){
                            var row=NodeRegistry.require(node.typeId()).layout(new NodeState(node.properties())).rows().stream().filter(r->r.id().equals(leaf.property())).findFirst().orElseThrow();
                            if(row.editor() instanceof Editor.Trigger trigger&&!trigger.targets().isEmpty())for(String target:trigger.targets())targets.add("node"+i+"/"+target);
                            else targets.add("node"+i+":"+leaf.property());found=true;
                        }else if(origin!=null&&leaf.path().size()>=origin.instances().size()&&leaf.path().subList(0,origin.instances().size()).equals(origin.instances().stream().map(v->v.nodeId()).toList())){
                            var parts=new ArrayList<String>();leaf.path().subList(origin.instances().size(),leaf.path().size()).forEach(id->parts.add(id.toString()));parts.add(leaf.node().toString());
                            for(String path:com.vin.easyknack.compiler.CompiledManualTargets.read(node).getOrDefault(String.join("/",parts),List.of())){targets.add("node"+i+(path.isEmpty()?"":"/"+path)+":"+leaf.property());found=true;}
                        }
                    }
                    if(!found)throw new IllegalArgumentException(AppText.format("group.editor.exportTriggerTarget",parameter.label(),leaf.property()));
                }
                result.add(new Parameter(parameter.property(),parameter.label(),parameter.id(),new Editor.Trigger(List.copyOf(targets)),parameter.port()));
                continue;
            }
            var leaves=new ArrayList<Leaf>();propertyLeaves(groups,descriptor,parameter.property(),List.of(instance.id()),leaves,new HashSet<>());
            if(leaves.isEmpty())throw new IllegalArgumentException(AppText.format("group.editor.exportNoTargets",parameter.label()));
            for(var leaf:leaves){
                var node=order.stream().filter(n->matches(flat.origins().get(n.id()),leaf)).findFirst().orElse(null);
                if(node==null){bindCompiled(parameter,leaf,flat,order,dynamic,patched);continue;}
                var definition=NodeRegistry.require(node.typeId());var state=new NodeState(node.properties());var key=new PropertyId(leaf.property());
                if(parameter.editor() instanceof VectorEditor){
                    var target=definition.processor().contract();var fields=target.vectorFields(key);
                    if(fields.size()!=3)throw new IllegalArgumentException(AppText.format("group.editor.exportScalar",parameter.label(),leaf.property()));
                    var source=ParameterContract.builder().vector(parameter.id()).build().fields();
                    for(int axis=0;axis<3;axis++){
                        String expression="p."+NativeContractGenerator.fieldName(source.get(axis));
                        String encoded=Base64.getUrlEncoder().withoutPadding().encodeToString(expression.getBytes(StandardCharsets.UTF_8));
                        int offset=target.scalarTokenOffsets(definition,state).get(fields.get(axis));
                        if(dynamic.computeIfAbsent(node.id(),id->new HashMap<>()).putIfAbsent(offset,encoded)!=null)throw new IllegalArgumentException(AppText.format("group.editor.exportOverlap",parameter.label()));
                    }
                    continue;
                }
                var field=definition.processor().contract().fields().stream().filter(f->key.equals(f.id())&&(f.kind()==ParameterContract.Kind.VALUE||f.kind()==ParameterContract.Kind.INTEGER)).findFirst().orElseThrow(()->new IllegalArgumentException(AppText.format("group.editor.exportScalar",parameter.label(),leaf.property())));
                int token=definition.processor().contract().scalarTokenOffsets(definition,state).get(key);
                String value="p."+parameter.id().value()+"_value";
                if(definition.defaults().get(leaf.property()) instanceof GLNodeValue.BooleanValue)value="("+value+" != 0 ? 1 : 0)";
                else if(field.kind()==ParameterContract.Kind.INTEGER)value="static_cast<int>("+value+")";
                String expression=(field.kind()==ParameterContract.Kind.INTEGER||definition.defaults().get(leaf.property()) instanceof GLNodeValue.BooleanValue?"std::to_string(":"parameterNumber(")+value+")";
                String encoded=Base64.getUrlEncoder().withoutPadding().encodeToString(expression.getBytes(StandardCharsets.UTF_8));
                if(dynamic.computeIfAbsent(node.id(),id->new HashMap<>()).putIfAbsent(token,encoded)!=null)throw new IllegalArgumentException(AppText.format("group.editor.exportOverlap",parameter.label()));
            }
            result.add(parameter);
        }
        return List.copyOf(result);
    }
    private static void bindCompiled(Parameter parameter,Leaf leaf,GLCompositeFlattenResult flat,List<GLGraphNode> order,Map<GLNodeId,Map<Integer,String>> dynamic,Set<String> patched){
        int axes=parameter.editor() instanceof VectorEditor?3:1;
        for(int axis=0;axis<axes;axis++){
            boolean found=false;
            for(var node:order){
                var origin=flat.origins().get(node.id());
                if(origin==null||leaf.path().size()<origin.instances().size()||!leaf.path().subList(0,origin.instances().size()).equals(origin.instances().stream().map(v->v.nodeId()).toList()))continue;
                var parts=new ArrayList<String>();leaf.path().subList(origin.instances().size(),leaf.path().size()).forEach(id->parts.add(id.toString()));parts.add(leaf.node().toString());
                if(parts.isEmpty()||!parts.get(0).equals(origin.sourceNodeId().toString()))continue;parts.remove(0);
                String key=String.join("/",parts)+":"+leaf.property()+(axes==3?"#"+axis:"");
                var paths=com.vin.easyknack.compiler.CompiledParameterTargets.read(node).getOrDefault(key,List.of());if(paths.isEmpty())continue;
                var contract=NodeRegistry.require(node.typeId()).processor().contract();int token=contract.scalarTokenOffsets(NodeRegistry.require(node.typeId()),new NodeState(node.properties())).get(new PropertyId("program"));
                var changes=dynamic.computeIfAbsent(node.id(),id->new HashMap<>());
                String expression=changes.containsKey(token)?new String(Base64.getUrlDecoder().decode(changes.get(token)),StandardCharsets.UTF_8):"std::string(\""+new NodeState(node.properties()).text("program","")+"\")";
                String value=axes==3?"p."+parameter.id().value()+"_"+"xyz".charAt(axis)+"_value":"parameterNumber(p."+parameter.id().value()+"_value)";
                for(var path:paths){
                    if(!patched.add(node.id()+":"+path))throw new IllegalArgumentException(AppText.format("group.editor.exportOverlap",parameter.label()));
                    expression="replaceProgramToken("+expression+",{"+String.join(",",path.stream().map(Object::toString).toList())+"},"+value+")";
                }
                changes.put(token,Base64.getUrlEncoder().withoutPadding().encodeToString(expression.getBytes(StandardCharsets.UTF_8)));found=true;
            }
            if(!found)throw new IllegalArgumentException(AppText.format("group.editor.exportDomain",parameter.label()));
        }
    }
    private static boolean matches(GLCompositeOrigin origin,Leaf leaf){
        return origin!=null&&origin.sourceNodeId().equals(leaf.node())&&origin.instances().stream().map(v->v.nodeId()).toList().equals(leaf.path());
    }
    private static void propertyLeaves(GLCompositeGraphRegistry groups,GLCompositeNodeDescriptor d,String property,List<GLNodeId> path,List<Leaf> result,Set<String> visiting){
        String guard=d.assetId()+":"+property;if(!visiting.add(guard))throw new IllegalArgumentException(AppText.text("group.editor.exportCycle"));
        var asset=groups.findAsset(d.assetId()).orElseThrow();
        for(var mapping:d.propertyMappings())if(mapping.publicPropertyId().equals(property)){
            var node=asset.graph().findNode(mapping.internalNodeId()).orElseThrow();
            for(var value:mapping.values().entrySet()){
                double number;try{number=Double.parseDouble(value.getKey());}catch(NumberFormatException error){throw new IllegalArgumentException(AppText.format("group.editor.exportMapping",property));}
                if((number!=0&&number!=1)||!(value.getValue() instanceof GLNodeValue.BooleanValue flag)||flag.value()!=(number!=0))throw new IllegalArgumentException(AppText.format("group.editor.exportMapping",property));
            }
            var nested=groups.findComposite(node.typeId()).orElse(null);
            if(nested==null)result.add(new Leaf(path,node.id(),mapping.internalPropertyId()));
            else {var next=new ArrayList<>(path);next.add(node.id());propertyLeaves(groups,nested,mapping.internalPropertyId(),next,result,visiting);}
        }
        visiting.remove(guard);
    }
    private static void triggerLeaves(GLCompositeGraphRegistry groups,GLCompositeNodeDescriptor d,GLCompositePortMapping p,List<GLNodeId> path,List<Leaf> result,Set<String> visiting){
        String guard=d.assetId()+":"+p.publicPort().id();if(!visiting.add(guard))throw new IllegalArgumentException(AppText.text("group.editor.exportCycle"));
        var asset=groups.findAsset(d.assetId()).orElseThrow();var endpoints=new LinkedHashSet<>(p.internalEndpoints());endpoints.addAll(GroupEditorCopies.targets(p));
        for(var endpoint:endpoints){
            var node=asset.graph().findNode(endpoint.nodeId()).orElseThrow();var nested=groups.findComposite(node.typeId()).orElse(null);
            if(nested==null)result.add(new Leaf(path,node.id(),endpoint.portId()));
            else {var child=GroupEditorCopies.groupPort(nested,endpoint.portId());if(child==null)throw new IllegalArgumentException(AppText.text("group.editor.exportNestedTrigger"));var next=new ArrayList<>(path);next.add(node.id());triggerLeaves(groups,nested,child,next,result,visiting);}
        }
        visiting.remove(guard);
    }
}
