package com.vin.easyknack.ui;

import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.model.*;
import com.vingame.glswing.node.composite.GLCompositeGraphRegistry;
import com.vingame.glswing.node.composite.GLCompositeForwarding;
import java.util.*;

/** Graph-only hints for conditional analysis controls; no model mutation or DSP query. */
final class AnalysisSourceKinds {
    enum Kind { SPECTRUM, CORRELATION, UNKNOWN }
    static GLGraphNode present(GLGraphNode node,GLNodeGraphSnapshot graph,GLCompositeGraphRegistry groups){
        if(!(NodeRegistry.find(node.typeId()).orElse(null) instanceof SpectrumViewerNode))return node;
        var kind=input(graph,node.id(),"analysis",groups,new HashSet<>());
        return node.withProperty(SpectrumViewerNode.SOURCE_KIND,GLNodeValue.of(kind.name().toLowerCase(Locale.ROOT)));
    }
    private static Kind input(GLNodeGraphSnapshot graph,GLNodeId node,String port,GLCompositeGraphRegistry groups,Set<String> seen){
        var source=graph.connections().stream().filter(c->c.input().nodeId().equals(node)&&c.input().portId().equals(port)).map(GLGraphConnection::output).findFirst();
        return source.map(s->output(graph,s,groups,seen)).orElse(Kind.UNKNOWN);
    }
    private static Kind output(GLNodeGraphSnapshot graph,GLNodeEndpoint endpoint,GLCompositeGraphRegistry groups,Set<String> seen){
        if(!seen.add(graph.graphId()+"/"+endpoint))return Kind.UNKNOWN;
        var node=graph.findNode(endpoint.nodeId()).orElse(null);if(node==null)return Kind.UNKNOWN;
        var definition=NodeRegistry.find(node.typeId()).orElse(null);
        if(definition instanceof SpectrumCorrelationNode)return Kind.CORRELATION;
        if(definition instanceof AnalysisAverageNode)return input(graph,node.id(),"analysis",groups,seen);
        if(definition!=null){
            var port=definition.layout(new NodeState(node.properties())).rows().stream().filter(r->r.id().equals(endpoint.portId())).findFirst().orElse(null);
            if(port!=null&&port.dataType()==PortDataType.SPECTRUM)return Kind.SPECTRUM;
            if(definition instanceof FFTAnalysisNode)return Kind.SPECTRUM;
        }
        var composite=groups.findComposite(node.typeId()).orElse(null);
        if(composite!=null){
            var asset=groups.findAsset(composite.assetId()).orElse(null);
            var port=composite.portMappings().stream().filter(p->p.publicPort().direction()==GLPortDirection.OUTPUT&&p.publicPort().id().equals(endpoint.portId())).findFirst().orElse(null);
            if(asset!=null&&port!=null){
                var kinds=port.internalEndpoints().stream().map(e->GLCompositeForwarding.isInput(e)?input(graph,node.id(),e.portId(),groups,new HashSet<>(seen)):output(asset.graph(),e,groups,new HashSet<>(seen))).distinct().toList();
                if(kinds.size()==1)return kinds.get(0);
            }
        }
        return Kind.UNKNOWN;
    }
    static boolean visible(GLGraphNode model,String property){
        var definition=NodeRegistry.find(model.typeId()).orElse(null);
        if(!(definition instanceof SpectrumViewerNode))return true;
        return definition.layout(new NodeState(model.properties())).rows().stream().filter(r->r.id().equals(property)).findFirst().map(NodeBuilder.Row::isVisible).orElse(true);
    }
}
