package com.vin.easyknack.ui;

import com.vin.easyknack.nodes.*;
import com.vin.easyknack.audio.AudioAnalysis;
import com.vingame.glswing.node.model.*;
import com.vingame.glswing.node.composite.*;
import com.vingame.glswing.ui.*;
import java.util.*;
import java.io.StringWriter;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlexibleNumericObserversTest {
    @Test @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="easyknack.test.audio",matches="true")
    void nativeObserversSupportWideRecordingsWithoutCallbackAllocations()throws Exception{
        var directory=java.nio.file.Files.createTempDirectory(java.nio.file.Path.of("target"),"flexible-observers-").toAbsolutePath();
        RateConverterTest.compileAndRun(java.nio.file.Path.of("native/audio-host/tests/FlexibleObserversTest.cpp").toAbsolutePath(),directory.resolve("test.exe"),directory);
    }
    @Test @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="easyknack.test.audio",matches="true")
    void hostKeepsRowsWhenRecorderInputsChange()throws Exception{
        var id=GLNodeId.random();var definition=new MeasurementRecorderNode();var graph=new GLNodeGraph();
        graph.edit("Recorder",e->e.addNode(new GLGraphNode(id,definition.registration().id(),definition.defaults())));
        try(var host=new com.vin.easyknack.audio.AudioHostClient()){
            host.start(java.nio.file.Path.of(System.getProperty("easyknack.test.host")),true);
            host.command(com.vin.easyknack.audio.AudioGraphEncoder.encode(graph.snapshot()));host.command("PLAY");host.command("TRIGGER "+id+":record");
            GLNodeValue table=awaitRows(host,id,MeasurementTable.empty(),1);
            var properties=new HashMap<>(definition.defaults());properties.put("inputs",GLNodeValue.of(64));
            for(int i=0;i<64;i++)properties.put("value-"+i,GLNodeValue.of(i+.5));
            var expanded=new GLNodeGraph();expanded.edit("Expand",e->e.addNode(new GLGraphNode(id,definition.registration().id(),properties)));
            host.command(com.vin.easyknack.audio.AudioGraphEncoder.encode(expanded.snapshot()));host.command("TRIGGER "+id+":record");
            table=awaitRows(host,id,table,2);
            var row=((GLNodeValue.ListValue)MeasurementTable.rows(table).get(1)).values();assertEquals(66,row.size());assertEquals(63.5,row.get(65).toJavaValue());
            assertEquals(3,((GLNodeValue.ListValue)MeasurementTable.rows(table).get(0)).values().size());host.command("STOP");
        }
    }
    private static GLNodeValue awaitRows(com.vin.easyknack.audio.AudioHostClient host,GLNodeId id,GLNodeValue table,int count)throws Exception{
        long end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
        while(MeasurementTable.rows(table).size()<count&&System.nanoTime()<end){Thread.sleep(25);table=MeasurementTable.merge(table,AudioAnalysis.parse(host.command("ANALYSIS")).get(id.toString()));}
        assertEquals(count,MeasurementTable.rows(table).size());return table;
    }
    @Test void observersExposeAndEncodeEveryInputWithoutAnEightSlotLimit(){
        for(var definition:List.of(new ValueViewerNode(),new MeasurementRecorderNode())){
            var values=new HashMap<>(definition.defaults());values.put("inputs",GLNodeValue.of(64));
            var state=new NodeState(values);
            assertEquals(64,ValueSeries.visible(state,64).size());
            assertEquals(64,definition.layout(state).rows().stream().filter(r->r.id().startsWith("value-")).count());
            assertTrue(definition.processor().contract().inputs(state).contains(new PropertyId("value-63")));
            assertNotNull(definition.encode(state,p->p.value().equals("record")?-1:Integer.parseInt(p.value().substring(6))));
        }
    }
    static AudioAnalysis.Frame packet(int count,int rows,long session){
        float[] v=new float[12+rows*(4+count*2)];v[0]=MeasurementTable.MAGIC;v[1]=2;v[2]=count;v[3]=rows;
        MeasurementRecorderTest.words(v,8,session);
        for(int i=0;i<rows;i++){int p=12+i*(4+count*2);MeasurementRecorderTest.words(v,p,48000L*i);for(int j=0;j<count;j++){v[p+4+2*j]=1;v[p+5+2*j]=100*i+j;}}
        return new AudioAnalysis.Frame(0,48000,0,v);
    }
    @Test void addingInputsKeepsOldRowsAndCapturesTheEntireNextRow()throws Exception{
        var old=MeasurementTable.merge(MeasurementTable.empty(),packet(1,1,7));
        var table=MeasurementTable.merge(old,packet(64,2,7));
        assertEquals(2,MeasurementTable.rows(table).size());
        assertEquals(3,((GLNodeValue.ListValue)MeasurementTable.rows(table).get(0)).values().size());
        var row=((GLNodeValue.ListValue)MeasurementTable.rows(table).get(1)).values();assertEquals(66,row.size());assertEquals(163.,row.get(row.size()-1).toJavaValue());
        var csv=new StringWriter();MeasurementTable.csv(table,java.util.stream.IntStream.range(0,64).mapToObj(i->"Value "+i).toArray(String[]::new),csv,false);
        assertTrue(csv.toString().contains(",162.0,163.0\r\n"));
        // The large transport is self-delimiting and exceeds the old FFT-sized ceiling.
        var big=packet(64,600,8);StringBuilder wire=new StringBuilder("OK 2 recorder 0 48000 0 0 ").append(big.values().length);
        for(float v:big.values())wire.append(' ').append(v);
        assertEquals(big.values().length,AudioAnalysis.parse(wire.toString()).get("recorder").values().length);
    }
    @Test void manyViewerSeriesAndTheirCsvWorkInHistoryMode()throws Exception{
        var history=new ValueHistory();history.configure(64,1);
        float[] values=new float[8+64*3];values[0]=1;values[1]=10;values[2]=1;values[4]=10;
        for(int i=0;i<64;i++)Arrays.fill(values,8+i*3,11+i*3,i);
        history.accept(new AudioAnalysis.Frame(64,1000,0,values));
        var snapshot=history.snapshot(null,null,false);assertEquals(63,snapshot.value()[63][0]);
        var csv=new StringWriter();ValueViewerExport.encodeCsv(snapshot,csv,false,false);assertEquals(2,csv.toString().lines().count());assertTrue(csv.toString().contains("Value 64 max"));
        var theme=ApplicationTheme.current().theme();
        assertTrue(ValueViewerPanel.preferredHeight(1,false,theme)<ValueViewerPanel.preferredHeight(2,false,theme));
        assertTrue(ValueViewerPanel.preferredHeight(1,true,theme)<ValueViewerPanel.preferredHeight(1,false,theme));
        assertEquals(20,ValueViewerPanel.preferredHeight(2,false,theme)-ValueViewerPanel.preferredHeight(1,false,theme));
        assertEquals(20,ValueViewerPanel.preferredHeight(2,true,theme)-ValueViewerPanel.preferredHeight(1,true,theme));
        var custom=theme.withValues(theme.values().with("easyknack.viewer.rowHeight","28"));
        assertEquals(104+16*28,ValueViewerPanel.preferredHeight(16,false,custom));
        assertEquals(56+16*28,ValueViewerPanel.preferredHeight(16,true,custom));
    }
    @Test void viewerGrowsWhenInputsAreAddedAndPreservesManualExtraHeight()throws Exception{
        SwingUtilities.invokeAndWait(()->{try(var c=new WorkspaceController()){
            var definition=new ValueViewerNode();var id=GLNodeId.random();var graph=new GLNodeGraph();
            graph.edit("Viewer",e->e.addNode(new GLGraphNode(id,definition.registration().id(),definition.defaults())));
            c.openDocument("Viewer",new com.vingame.glswing.node.document.GLNodeGraphDocument(new com.vingame.glswing.node.document.GLNodeGraphAsset("root",1,com.vingame.glswing.node.document.GLNodeGraphAssetKind.PROJECT,graph.snapshot(),com.vingame.glswing.node.binding.GLNodeEditorViewState.empty())));
            java.util.function.Supplier<com.vingame.glswing.node.GLNode> node=()->c.workspace().editor().getNodes().get(0);
            float initial=node.get().getHeight();c.setNodeProperty(id,ValueViewerNode.COUNT,GLNodeValue.of(16));
            var panel=GroupEditingTest.descendants(node.get()).filter(ValueViewerPanel.class::isInstance).map(ValueViewerPanel.class::cast).findFirst().orElseThrow();
            assertEquals(104+16*20,panel.getPreferredGLSize().height(),"Compact histories reserve 20 pixels per value");
            panel.options("history;overlay");
            assertEquals(104+16*20,panel.getPreferredGLSize().height(),"Overlay retains room for all series labels");
            var theme=panel.getGLTheme();
            panel.setGLTheme(theme.withValues(theme.values().with("easyknack.viewer.rowHeight","28")));
            assertEquals(104+16*28,panel.getPreferredGLSize().height(),"Theme changes update existing viewers immediately");
            assertTrue(node.get().getHeight()>initial,"Adding inputs still grows the viewer");
            float large=node.get().getHeight()+100;node.get().setSize(node.get().getWidth(),large);
            c.setNodeProperty(id,ValueViewerNode.WINDOW,GLNodeValue.of(20));assertEquals(large,node.get().getHeight());
        }});
    }
    @Test void groupOutputsOfferTheSharedUnitChoiceWithoutChangingTheirPortContract()throws Exception{
        SwingUtilities.invokeAndWait(()->{try(var c=new WorkspaceController()){
            c.openDocument("Units",GroupUnitsTest.document(false));c.workspace().openComposite("test.asset");
            var ui=c.workspace().interfaceEditor();
            GroupEditingTest.descendants(ui).filter(n->n instanceof GLList<?> l&&l.getModel().getSize()>0&&l.getModel().getElementAt(0) instanceof GLCompositePortMapping m&&m.publicPort().direction()==GLPortDirection.OUTPUT).map(GLList.class::cast).findFirst().orElseThrow().setSelectedIndex(0);
            var settings=GroupEditingTest.descendants(ui).filter(GroupInputSettings.class::isInstance).map(GroupInputSettings.class::cast).findFirst().orElseThrow();
            assertTrue(settings.initialUnit.isVisible());assertTrue(settings.initialUnit.getItems().contains(UnitFormat.DB));
            var port=ui.selectedPort();settings.initialUnit.setSelectedItem(UnitFormat.DB);
            assertEquals("db",ui.selectedPort().presentation().editorOptions().get(GroupUnits.INITIAL).toJavaValue());
            assertEquals(port.publicPort(),ui.selectedPort().publicPort());assertEquals(port.internalEndpoint(),ui.selectedPort().internalEndpoint());
            assertEquals(GLNodeInputEditorRegistry.NONE,ui.selectedPort().presentation().inputEditorId());
            settings.initialUnit.setSelectedItem(UnitFormat.HZ);
            assertDoesNotThrow(c::audioGraph,"An unformatted numeric output can acquire a unit without an incompatible Factor-to-Hz conversion");
            c.history().undo();
            c.history().undo();assertFalse(ui.selectedPort().presentation().editorOptions().containsKey(GroupUnits.INITIAL));
        }});
    }
}
