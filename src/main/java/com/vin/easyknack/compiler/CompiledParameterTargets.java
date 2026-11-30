package com.vin.easyknack.compiler;

import java.util.*;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.composite.GLCompositeFlattenResult;
import com.vingame.glswing.node.model.*;

/** Compile-time addresses into encoded programs; never inferred by sampling parameter values. */
public final class CompiledParameterTargets {
    public static final String PROPERTY="easyknack.compiledParameterTargets";
    public static Map<String,List<List<Integer>>> collect(List<GLGraphNode> nodes,GLCompositeFlattenResult flat,Map<GLNodeId,Integer> starts,GLNodeId owner){
        var result=new LinkedHashMap<String,List<List<Integer>>>();
        for(var node:nodes){
            var start=starts.get(node.id());if(start==null)continue;
            var definition=NodeRegistry.require(node.typeId());var state=new NodeState(node.properties());var contract=definition.processor().contract();
            var offsets=contract.scalarTokenOffsets(definition,state);var local=new LinkedHashMap<String,List<List<Integer>>>();
            for(var field:contract.fields())if(field.kind()==ParameterContract.Kind.VALUE||field.kind()==ParameterContract.Kind.INTEGER){
                var value=node.properties().getOrDefault(field.id().value(),definition.defaults().get(field.id().value()));
                if(value!=null&&(value.toJavaValue() instanceof Number||value.toJavaValue() instanceof Boolean))
                    local.put(node.id()+":"+field.id().value(),List.of(List.of(start+offsets.get(field.id()))));
            }
            for(var row:definition.layout(state).rows())if(row.editor() instanceof VectorEditor){
                var fields=contract.vectorFields(new PropertyId(row.id()));
                for(int axis=0;axis<fields.size();axis++)local.put(node.id()+":"+row.id()+"#"+axis,List.of(List.of(start+offsets.get(fields.get(axis)))));
            }
            var program=offsets.get(new PropertyId("program"));
            if(program!=null)read(node).forEach((key,paths)->{
                var extended=new ArrayList<List<Integer>>();for(var path:paths){var next=new ArrayList<Integer>();next.add(start+program);next.addAll(path);extended.add(List.copyOf(next));}local.put(node.id()+"/"+key,extended);
            });
            local.forEach((key,paths)->{
                String source=key;add(result,source,paths);
                var origin=flat.origins().get(node.id());
                if(origin!=null){
                    if(key.startsWith(node.id()+":")||key.startsWith(node.id()+"/"))source=origin.sourceNodeId()+key.substring(node.id().toString().length());
                    add(result,source,paths);
                    for(int i=origin.instances().size()-1;i>=0;i--){source=origin.instances().get(i).nodeId()+"/"+source;add(result,source,paths);}
                }
            });
        }
        var relative=new LinkedHashMap<String,List<List<Integer>>>();
        result.forEach((key,paths)->{if(key.startsWith(owner+"/"))relative.put(key.substring(owner.toString().length()+1),paths);});
        return relative;
    }
    private static void add(Map<String,List<List<Integer>>> result,String key,List<List<Integer>> paths){
        var values=result.computeIfAbsent(key,k->new ArrayList<>());for(var path:paths)if(!values.contains(path))values.add(path);
    }
    public static Map<String,List<List<Integer>>> read(GLGraphNode node){
        var raw=node.properties().get(PROPERTY);if(raw==null)return Map.of();var result=new LinkedHashMap<String,List<List<Integer>>>();
        if(raw.toJavaValue() instanceof Map<?,?> map)map.forEach((key,value)->{var paths=new ArrayList<List<Integer>>();for(var path:(List<?>)value)paths.add(((List<?>)path).stream().map(v->((Number)v).intValue()).toList());result.put(key.toString(),paths);});return result;
    }
    public static Map<GLNodeId,Integer> graphStarts(String program,List<GLGraphNode> nodes){
        var tokens=program.split("\\s+");var result=new HashMap<GLNodeId,Integer>();
        for(var node:nodes)for(int i=0;i+3<tokens.length;i++)if(tokens[i].equals(node.id().toString())&&tokens[i+1].equals(NodeRegistry.require(node.typeId()).processor().id())&&tokens[i+2].startsWith("!")){result.put(node.id(),i+3);break;}
        return result;
    }
}
