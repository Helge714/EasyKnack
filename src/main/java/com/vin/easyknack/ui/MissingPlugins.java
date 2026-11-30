package com.vin.easyknack.ui;
import java.util.*;
import com.vin.easyknack.nodes.NodeRegistry;
import com.vingame.glswing.node.model.*;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.composite.*;
/** Ephemeral execution projection. Source graphs, editor values and wires remain untouched. */
final class MissingPlugins {
 static boolean missing(String type,GLCompositeGraphRegistry groups){return NodeRegistry.find(type).isEmpty()&&groups.findComposite(type).isEmpty();}
 static GLNodeGraphSnapshot executable(GLNodeGraphSnapshot graph,GLCompositeGraphRegistry groups){
  var missing=new HashSet<GLNodeId>();for(var node:graph.nodes())if(missing(node.typeId(),groups))missing.add(node.id());
  if(missing.isEmpty())return graph;
  return new GLNodeGraphSnapshot(graph.graphId(),graph.revision(),graph.nodes().stream().filter(n->!missing.contains(n.id())).toList(),graph.connections().stream().filter(w->!missing.contains(w.output().nodeId())&&!missing.contains(w.input().nodeId())).toList());
 }
 static GLNodeGraphAsset executable(GLNodeGraphAsset asset,GLCompositeGraphRegistry groups){
  var graph=executable(asset.graph(),groups);if(graph==asset.graph())return asset;
  var ids=new HashSet<GLNodeId>();graph.nodes().forEach(n->ids.add(n.id()));var d=asset.compositeDescriptor();
  if(d!=null)d=new GLCompositeNodeDescriptor(d.nodeTypeId(),d.assetId(),d.minimumAssetVersion(),d.portMappings().stream().map(p->p.withEndpoints(p.internalEndpoints().stream().filter(e->ids.contains(e.nodeId())).toList())).toList(),d.properties(),d.propertyMappings().stream().filter(p->ids.contains(p.internalNodeId())).toList());
  return new GLNodeGraphAsset(asset.id(),asset.version(),asset.kind(),graph,asset.viewState(),asset.metadata(),d);
 }
 static List<GLGraphDiagnostic> diagnostics(GLNodeGraphSnapshot graph,GLCompositeGraphRegistry groups,java.util.function.Function<String,String> reason){
  var result=new ArrayList<GLGraphDiagnostic>();
  for(var node:graph.nodes())if(missing(node.typeId(),groups)){
   var message=reason.apply(node.typeId());result.add(new GLGraphDiagnostic(GLGraphDiagnostic.Severity.ERROR,"plugin.missing",message,Set.of(node.id()),Set.of()));
   for(var wire:graph.connections())if(wire.output().nodeId().equals(node.id()))result.add(new GLGraphDiagnostic(GLGraphDiagnostic.Severity.ERROR,"plugin.missing-connection",message,Set.of(),Set.of(wire.id())));
  }return result;
 }
}
