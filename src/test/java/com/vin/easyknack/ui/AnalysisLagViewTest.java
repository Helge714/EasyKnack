package com.vin.easyknack.ui;

import com.vin.easyknack.nodes.*;
import com.vin.easyknack.audio.AudioAnalysis;
import com.vingame.glswing.node.model.*;
import com.vingame.glswing.node.composite.*;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.binding.GLNodeEditorViewState;
import java.util.*;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.vin.easyknack.ui.AdvancedSourceExportTest.*;

class AnalysisLagViewTest {
    @Test void croppingPreservesRawLagIndicesAndMirroredDefault()throws Exception{
        SwingUtilities.invokeAndWait(()->{try{
            var plot=new AnalysisEditor.Plot(true,true);plot.bind("lags");
            AudioAnalysis.publish(Map.of("lags",new AudioAnalysis.Frame(0,0,.1,true,new float[]{1,.8f,.6f,.4f,.2f})));
            assertEquals(-100,plot.snapshot().minimumX());assertEquals(100,plot.snapshot().maximumX());
            assertTrue(plot.description().contains("5/5"));
            plot.setCorrelationView(false,.05);var s=plot.snapshot();
            assertEquals(0,s.minimumX());assertEquals(50,s.maximumX());
            assertEquals(50,s.sampleX(2));assertEquals(2,s.nearestIndex(50));assertEquals(1,s.position(50));
            assertFalse(s.mirrored());assertEquals(s.correlationView(),plot.expandedCopy().snapshot().correlationView());
            assertEquals(3,s.visibleValueCount());assertTrue(plot.description().contains("3/5"));
            var csv=csv(s);
            assertEquals(4,csv.lines().count()); // header + lags 0,25,50 ms
            assertFalse(csv.contains("75.0"));
            plot.setCorrelationView(true,.05);s=plot.snapshot();assertEquals(-50,s.minimumX());
            assertEquals(3,s.visibleValueCount()); // mirrored copies are not additional measurements
            assertEquals(2,s.withView(new AnalysisChart.View(.75,1,-1,1),Double.NaN,Double.NaN).visibleValueCount());
            assertEquals(2,s.withView(new AnalysisChart.View(0,.25,-1,1),Double.NaN,Double.NaN).visibleValueCount());
            assertEquals(.5,s.position(0));assertEquals(2,s.nearestIndex(-50));
            csv=csv(s);assertEquals(6,csv.lines().count());
            plot.setCorrelationView(false,10);assertEquals(100,plot.snapshot().maximumX());
            AudioAnalysis.publish(Map.of("lags",new AudioAnalysis.Frame(0,0,24000,new float[]{0,1,0})));
            assertEquals(24000,plot.snapshot().maximumX()); // spectral axes are unaffected
            assertEquals(3,plot.snapshot().visibleValueCount());
            assertEquals(1,plot.snapshot().withView(new AnalysisChart.View(.25,.75,-1,1),Double.NaN,Double.NaN).visibleValueCount());
        }finally{AudioAnalysis.clear();}});
    }
    @Test void offlineInferenceFollowsCorrelationAveragingAndGroupOutputs(){
        var graph=new GLNodeGraph();var groups=new GLCompositeGraphRegistry();
        var fft=add(graph,new SpectrumNode());var correlation=add(graph,new SpectrumCorrelationNode());
        var mean=add(graph,new AnalysisAverageNode());var viewer=add(graph,new SpectrumViewerNode());
        connect(graph,correlation,"analysis",mean,"analysis");connect(graph,mean,"out",viewer,"analysis");
        var model=graph.snapshot().findNode(viewer).orElseThrow();
        assertTrue(AnalysisSourceKinds.visible(AnalysisSourceKinds.present(model,graph.snapshot(),groups),"mirror-lags"));
        graph.edit("Rewire",e->{for(var wire:graph.snapshot().connections())if(wire.input().nodeId().equals(viewer))e.removeConnection(wire.id());});
        connect(graph,fft,"analysis",viewer,"analysis");
        var presented=AnalysisSourceKinds.present(model,graph.snapshot(),groups);
        assertFalse(AnalysisSourceKinds.visible(presented,"mirror-lags"));
        assertTrue(AnalysisSourceKinds.visible(presented.withProperty("view",GLNodeValue.of("correlation")),"mirror-lags"));
        assertFalse(model.properties().containsKey(SpectrumViewerNode.SOURCE_KIND));
        var descriptor=new GLCompositeNodeDescriptor("test.lags","test.lags.asset",1,List.of(output("out",SignalCategory.ANALYSIS,correlation,"analysis")));
        groups.registerAsset(new GLNodeGraphAsset("test.lags.asset",1,GLNodeGraphAssetKind.COMPOSITE,graph.snapshot(),GLNodeEditorViewState.empty(),Map.of(),descriptor));
        var root=new GLNodeGraph();var instance=GLNodeId.random();root.edit("Group",e->e.addNode(new GLGraphNode(instance,"test.lags",Map.of())));
        var outerViewer=add(root,new SpectrumViewerNode());connect(root,instance,"out",outerViewer,"analysis");
        assertTrue(AnalysisSourceKinds.visible(AnalysisSourceKinds.present(root.snapshot().findNode(outerViewer).orElseThrow(),root.snapshot(),groups),"mirror-lags"));
    }
    @Test void realInspectorReactsToRewiringWithoutAudioHost()throws Exception{
        SwingUtilities.invokeAndWait(()->{try(var c=new WorkspaceController()){
            var graph=c.workspace().currentGraph();var fft=add(graph,new SpectrumNode());var corr=add(graph,new SpectrumCorrelationNode());var viewer=add(graph,new SpectrumViewerNode());
            connect(graph,fft,"analysis",viewer,"analysis");
            var view=c.workspace().editor().getNodes().stream().filter(n->AudioNodeFactory.idOf(n).filter(viewer::equals).isPresent()).findFirst().orElseThrow();
            c.workspace().setInspectorVisible(true);c.workspace().editor().setSelectedNode(view);c.workspace().propertyInspector().refresh();
            assertFalse(has(c,"mirror-lags"));
            graph.edit("Rewire",e->{for(var wire:graph.snapshot().connections())if(wire.input().nodeId().equals(viewer))e.removeConnection(wire.id());});
            connect(graph,corr,"analysis",viewer,"analysis");c.workspace().propertyInspector().synchronizeCustomProperties();
            assertTrue(has(c,"mirror-lags"));
            c.setNodeProperty(viewer,SpectrumViewerNode.FULL_LAG,GLNodeValue.of(false));
            assertTrue(c.workspace().propertyInspector().getGLChildren().stream().anyMatch(n->n instanceof com.vingame.glswing.ui.GLUnitSlider));
            assertFalse(c.snapshotDocument().root().graph().findNode(viewer).orElseThrow().properties().containsKey(SpectrumViewerNode.SOURCE_KIND));
        }});
    }
    private static boolean has(WorkspaceController c,String name){return c.workspace().propertyInspector().getGLChildren().stream().anyMatch(n->n.getName().equals(name));}
    private static String csv(AnalysisChart.Snapshot snapshot){var out=new java.io.StringWriter();try{AnalysisCsvExport.encode(snapshot,out);}catch(java.io.IOException e){throw new AssertionError(e);}return out.toString();}
}
