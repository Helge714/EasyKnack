package com.vin.easyknack.ui;
import java.util.*;
import com.vingame.glswing.node.composite.*;

/** Transient group buttons dispatch only along the current internal connections. */
final class GroupInputTriggers {
    static void fire(GLCompositeGraphRegistry groups,String instance,GLCompositeNodeDescriptor descriptor,GLCompositePortMapping port){
        dispatch(groups,instance,descriptor,port,false);
    }
    static void fireDriver(GLCompositeGraphRegistry groups,String instance,GLCompositeNodeDescriptor descriptor,GLCompositePortMapping port){
        dispatch(groups,instance,descriptor,port,true);
    }
    static Runnable driverAction(GLCompositeGraphRegistry groups,String instance,GLCompositeNodeDescriptor descriptor,GLCompositePortMapping port){
        var targets=new LinkedHashSet<String>();
        collect(groups,descriptor,port,"",targets,new HashSet<>());
        return ()->{
            for(String target:targets){
                int split=target.lastIndexOf(':');
                com.vin.easyknack.audio.ManualTriggers.fireDriver(instance+"/"+target.substring(0,split),target.substring(split+1));
            }
        };
    }
    private static void dispatch(GLCompositeGraphRegistry groups,String instance,GLCompositeNodeDescriptor descriptor,GLCompositePortMapping port,boolean driver){
        var targets=new LinkedHashSet<String>();collect(groups,descriptor,port,"",targets,new HashSet<>());
        for(String target:targets){int split=target.lastIndexOf(':');if(driver)com.vin.easyknack.audio.ManualTriggers.fireDriver(instance+"/"+target.substring(0,split),target.substring(split+1));else com.vin.easyknack.audio.ManualTriggers.fire(instance+"/"+target.substring(0,split),target.substring(split+1));}
    }
    private static void collect(GLCompositeGraphRegistry groups,GLCompositeNodeDescriptor descriptor,GLCompositePortMapping port,String path,Set<String> targets,Set<String> visiting){
        String key=descriptor.assetId()+"/"+port.publicPort().id();if(!visiting.add(key))return;
        var asset=groups.findAsset(descriptor.assetId()).orElseThrow();
        if(FormulaGroups.isFormula(asset)){
            var materialized=FormulaGroups.materialize(asset);var mapped=materialized.compositeDescriptor().portMappings().stream().filter(p->p.publicPort().id().equals(port.publicPort().id())).findFirst().orElse(null);
            if(mapped!=null&&mapped.isBound())targets.add(path+mapped.internalEndpoint().nodeId()+":"+mapped.internalEndpoint().portId());visiting.remove(key);return;
        }
        var endpoints=new LinkedHashSet<>(port.internalEndpoints());endpoints.addAll(GroupEditorCopies.targets(port));
        for(var endpoint:endpoints){
            var node=asset.graph().findNode(endpoint.nodeId()).orElse(null);if(node==null)continue;
            var nested=groups.findComposite(node.typeId()).orElse(null);
            if(nested==null){
                var definition=com.vin.easyknack.nodes.NodeRegistry.find(node.typeId()).orElse(null);
                var row=definition==null?null:definition.layout(new com.vin.easyknack.nodes.NodeState(node.properties())).rows().stream().filter(r->r.id().equals(endpoint.portId())).findFirst().orElse(null);
                if(row!=null&&row.editor() instanceof com.vin.easyknack.nodes.Editor.Trigger trigger&&!trigger.targets().isEmpty())for(String target:trigger.targets())targets.add(path+node.id()+"/"+target);
                else targets.add(path+node.id()+":"+endpoint.portId());
            }else{var child=GroupEditorCopies.groupPort(nested,endpoint.portId());if(child!=null)collect(groups,nested,child,path+node.id()+"/",targets,visiting);}
        }
        visiting.remove(key);
    }
}
