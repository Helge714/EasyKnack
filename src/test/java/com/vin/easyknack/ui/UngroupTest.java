package com.vin.easyknack.ui;

import java.util.*;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.vingame.glswing.node.model.*;
import com.vingame.glswing.node.binding.*;
import com.vingame.glswing.node.composite.*;
import com.vingame.glswing.node.document.*;
import com.vin.easyknack.nodes.*;

class UngroupTest {
    @Test void silentEditorFreeAudioInputDoesNotNeedAnIdentityConverter()throws Exception{
        SwingUtilities.invokeAndWait(()->{try(var c=new WorkspaceController()){
            var output=new OutputNode();var outputId=GLNodeId.random();
            var inner=new GLNodeGraphSnapshot(GLNodeGraphId.random(),0,List.of(new GLGraphNode(outputId,output.registration().id(),output.defaults())),List.of());
            var port=new GLCompositePortMapping(GLNodePortDescriptor.input("Audio",SignalCategory.AUDIO.valueTypeId(),false,1),new GLNodeEndpoint(outputId,"audio-in"),new GLCompositePortPresentation(GLNodeInputEditorRegistry.NONE,true,Map.of("default",GLNodeValue.of(0),GroupUnits.BASE,GLNodeValue.of("factor"))));
            var descriptor=new GLCompositeNodeDescriptor("test.group","test.silent",1,List.of(port));
            var child=new GLNodeGraphAsset("test.silent",1,GLNodeGraphAssetKind.COMPOSITE,inner,GLNodeEditorViewState.empty(),Map.of(),descriptor);
            var root=new GLNodeGraphSnapshot(GLNodeGraphId.random(),0,List.of(new GLGraphNode(GroupUnitsTest.GROUP,"test.group")),List.of());
            c.openDocument("Silent input",new GLNodeGraphDocument(new GLNodeGraphAsset("root",1,GLNodeGraphAssetKind.PROJECT,root,GLNodeEditorViewState.empty()),Map.of(child.id(),child),List.of()));
            c.workspace().editor().setSelectedNode(GroupUnitsTest.group(c));c.ungroupSelection();
            assertEquals(1,c.workspace().currentGraph().snapshot().nodes().size());
            assertEquals(output.registration().id(),c.workspace().currentGraph().snapshot().nodes().get(0).typeId());
            assertDoesNotThrow(c::audioGraph);
        }});
    }
    @Test void fanoutKeepsOnlyRealConversionsAndPreservesAuthoredConverters()throws Exception{
        SwingUtilities.invokeAndWait(()->{try(var c=new WorkspaceController()){
            var document=GroupUnitsTest.document(false);var asset=document.embeddedAssets().get("test.asset");var d=asset.compositeDescriptor();
            var second=GLNodeId.random();var authored=GLNodeId.random();var osc=new OscillatorNode();var converter=new UnitConverterNode();
            var nodes=new ArrayList<>(asset.graph().nodes());var properties=new HashMap<>(osc.defaults());properties.put("frequency.unit",GLNodeValue.of("khz"));
            nodes.add(new GLGraphNode(second,osc.registration().id(),properties).withExplicitProperty("frequency.unit",GLNodeValue.of("khz")));
            var unitProperties=new HashMap<>(converter.defaults());unitProperties.put("to",GLNodeValue.of("factor"));nodes.add(new GLGraphNode(authored,converter.registration().id(),unitProperties).withExplicitProperty("to",GLNodeValue.of("factor")));
            var ports=new ArrayList<>(d.portMappings());ports.set(0,ports.get(0).withEndpoints(List.of(new GLNodeEndpoint(GroupUnitsTest.OSC,"frequency"),new GLNodeEndpoint(second,"frequency"))));
            var descriptor=new GLCompositeNodeDescriptor(d.nodeTypeId(),d.assetId(),d.minimumAssetVersion(),ports,d.properties(),d.propertyMappings());
            var changed=new GLNodeGraphAsset(asset.id(),asset.version(),asset.kind(),new GLNodeGraphSnapshot(asset.graph().graphId(),asset.graph().revision(),nodes,asset.graph().connections()),asset.viewState(),asset.metadata(),descriptor);
            c.openDocument("Fanout",new GLNodeGraphDocument(document.root(),Map.of(changed.id(),changed),List.of()));
            assertEquals("khz",new NodeState(c.snapshotDocument().embeddedAssets().get("test.asset").graph().findNode(second).orElseThrow().properties()).text("frequency.unit",""));
            c.workspace().editor().setSelectedNode(GroupUnitsTest.group(c));c.ungroupSelection();
            var converters=c.workspace().currentGraph().snapshot().nodes().stream().filter(n->NodeRegistry.find(n.typeId()).orElse(null) instanceof UnitConverterNode).toList();
            assertEquals(2,converters.size(),converters.toString());
            assertEquals(1,converters.stream().filter(n->new NodeState(n.properties()).text("from","").equals("hz")&&new NodeState(n.properties()).text("to","").equals("khz")).count());
            assertEquals(1,converters.stream().filter(n->new NodeState(n.properties()).text("from","").equals("factor")&&new NodeState(n.properties()).text("to","").equals("factor")).count());
        }});
    }
    @Test void identityAdaptersDisappearButDefaultsConnectionsAndUndoSurvive()throws Exception{
        SwingUtilities.invokeAndWait(()->{for(boolean connected:List.of(false,true))try(var c=new WorkspaceController()){
            c.openDocument("Identity",GroupUnitsTest.document(false));
            c.setNodeProperty(GroupUnitsTest.GROUP,new PropertyId(GroupUnits.key("Pitch")),GLNodeValue.of(880.));
            var source=GLNodeId.random();
            if(connected)c.workspace().currentGraph().edit("Connect",e->{
                var value=new ValueNode();e.addNode(new GLGraphNode(source,value.registration().id(),value.defaults()));
                e.addConnection(new GLGraphConnection(GLNodeConnectionId.random(),new GLNodeEndpoint(source,"value-out"),new GLNodeEndpoint(GroupUnitsTest.GROUP,"Pitch")));
            });
            c.workspace().editor().setSelectedNode(GroupUnitsTest.group(c));c.ungroupSelection();
            var graph=c.workspace().currentGraph().snapshot();
            assertTrue(graph.nodes().stream().noneMatch(n->NodeRegistry.find(n.typeId()).orElse(null) instanceof UnitConverterNode));
            var oscillator=graph.nodes().stream().filter(n->n.typeId().equals(new OscillatorNode().registration().id())).findFirst().orElseThrow();
            assertEquals(880,new NodeState(oscillator.properties()).number("frequency",0));
            if(connected)assertTrue(graph.connections().stream().anyMatch(w->w.output().nodeId().equals(source)&&w.input().equals(new GLNodeEndpoint(oscillator.id(),"frequency"))));
            assertTrue(c.history().undo());assertTrue(c.workspace().currentGraph().snapshot().findNode(GroupUnitsTest.GROUP).isPresent());
            assertTrue(c.history().redo());assertEquals(graph.nodes(),c.workspace().currentGraph().snapshot().nodes());
        }});
    }
    @Test void instanceValuesUnitsConnectionsAndDefinitionSurviveWithUndo()throws Exception{
        SwingUtilities.invokeAndWait(()->{for(boolean nested:List.of(false,true))try(var c=new WorkspaceController()){
            c.openDocument("Ungroup",GroupUnitsTest.document(nested));
            c.setNodeProperty(GroupUnitsTest.GROUP,new PropertyId(GroupUnits.key("Pitch")),GLNodeValue.of(880.));
            c.setNodeProperty(GroupUnitsTest.GROUP,new PropertyId(GroupUnits.unitKey("Pitch")),GLNodeValue.of("khz"));
            var before=c.snapshotDocument();var original=GroupUnitsTest.group(c);original.setLocation(400,300);
            c.workspace().editor().setSelectedNode(original);c.ungroupSelection();
            var after=c.snapshotDocument();assertTrue(after.root().graph().findNode(GroupUnitsTest.GROUP).isEmpty());
            assertEquals(before.embeddedAssets().keySet(),after.embeddedAssets().keySet());
            assertTrue(c.audioGraph().contains("khz"),c.audioGraph());
            assertTrue(c.audioGraph().contains("0.88"),c.audioGraph());
            if(nested)assertTrue(after.root().graph().nodes().stream().anyMatch(n->n.typeId().equals("test.group")));
            assertFalse(c.selectedNodeIds().isEmpty());
            c.history().undo();assertTrue(c.workspace().currentGraph().snapshot().findNode(GroupUnitsTest.GROUP).isPresent());
            assertEquals(400,GroupUnitsTest.group(c).getX());assertEquals(300,GroupUnitsTest.group(c).getY());
            c.history().redo();assertTrue(c.workspace().currentGraph().snapshot().findNode(GroupUnitsTest.GROUP).isEmpty());
            assertEquals(after.root().graph().nodes(),c.snapshotDocument().root().graph().nodes());
        }});
    }
    @Test void nestedUngroupRebindsContainingBoundaryAndCanUndoAfterNavigation()throws Exception{
        SwingUtilities.invokeAndWait(()->{try(var c=new WorkspaceController()){
            c.openDocument("Nested",GroupUnitsTest.document(true));c.workspace().openComposite("test.outer.asset");
            var before=c.snapshotDocument().embeddedAssets().get("test.outer.asset");
            c.workspace().editor().setSelectedNode(GroupUnitsTest.group(c));c.ungroupSelection();
            var after=c.snapshotDocument().embeddedAssets().get("test.outer.asset");
            for(var port:after.compositeDescriptor().portMappings())for(var e:port.internalEndpoints())assertTrue(after.graph().findNode(e.nodeId()).isPresent());
            assertTrue(after.graph().nodes().stream().anyMatch(n->n.typeId().equals(new OscillatorNode().registration().id())));
            c.workspace().navigateBack();assertDoesNotThrow(()->c.audioGraph());assertFalse(c.history().canUndo());
            c.workspace().openComposite("test.outer.asset");assertTrue(c.history().undo());
            assertEquals(before.compositeDescriptor(),c.snapshotDocument().embeddedAssets().get("test.outer.asset").compositeDescriptor());
        }});
    }
    @Test void coreExpansionRetainsFanoutAndOnlyUnpacksOneInstance(){
        var input=GLNodeId.random();var a=GLNodeId.random();var b=GLNodeId.random();var group=GLNodeId.random();var other=GLNodeId.random();
        var d=new GLCompositeNodeDescriptor("test.group","test.asset",1,List.of(
            new GLCompositePortMapping(GLNodePortDescriptor.input("in","number",false,1),new GLNodeEndpoint(a,"in")).withEndpoints(List.of(new GLNodeEndpoint(a,"in"),new GLNodeEndpoint(b,"in")))));
        var asset=new GLNodeGraphAsset("test.asset",1,GLNodeGraphAssetKind.COMPOSITE,new GLNodeGraphSnapshot(GLNodeGraphId.random(),0,List.of(new GLGraphNode(a,"test.child"),new GLGraphNode(b,"test.child")),List.of()),new GLNodeEditorViewState(Map.of(a,new GLNodeViewState(20,30,100,60),b,new GLNodeViewState(220,130,200,80)),Map.of("composite.boundary.input",new GLNodeViewState(-10000,-10000,100,100))),Map.of(),d);
        var instance=new GLGraphNode(group,"test.group");
        var parent=new GLNodeGraphSnapshot(GLNodeGraphId.random(),0,List.of(new GLGraphNode(input,"test.source"),instance,new GLGraphNode(other,"test.group")),List.of(new GLGraphConnection(GLNodeConnectionId.random(),new GLNodeEndpoint(input,"out"),new GLNodeEndpoint(group,"in"))));
        var result=GLCompositeUngroup.expand(parent,new GLNodeEditorViewState(Map.of(group,new GLNodeViewState(400,300,200,100))),instance,asset);
        assertEquals(2,result.graph().connections().size());assertTrue(result.graph().findNode(other).isPresent());
        var left=result.viewState().nodes().get(result.nodeIds().get(a));var right=result.viewState().nodes().get(result.nodeIds().get(b));
        assertEquals(300,left.x());assertEquals(500,right.x());assertEquals(200,right.x()-left.x());
        assertEquals(500,(left.x()+right.x()+right.width())/2);assertEquals(350,(left.y()+right.y()+right.height())/2);
    }
}
