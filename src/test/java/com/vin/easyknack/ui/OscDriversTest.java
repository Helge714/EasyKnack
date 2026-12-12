package com.vin.easyknack.ui;

import com.vin.easyknack.audio.*;
import com.vin.easyknack.document.KnackDocumentCodec;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.model.*;
import com.vingame.glswing.ui.*;
import java.util.*;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OscDriversTest {
    static final OscInput.Endpoint ENDPOINT=new OscInput.Endpoint("127.0.0.1",19473);
    static OscDriverBinding binding(boolean direct){return new OscDriverBinding(ENDPOINT,"127.0.0.1","/pad",1,-1,1,direct,true,new GLDriverMapping(100,1000,false,false,false),.5,false,new ControlInterpolationSettings(true,8,35));}
    static OscInput.Event event(Object value){return new OscInput.Event(ENDPOINT,"127.0.0.1",new OscInput.Message("/pad",List.of(99,value)),System.nanoTime());}
    @Test void backgroundConfigurationUsesTheSameChoiceEncodingAsManualEdits()throws Exception{
        var worker=java.util.concurrent.Executors.newSingleThreadExecutor();
        try{
            SwingUtilities.invokeAndWait(()->{try(var workspace=new WorkspaceController()){
                var definition=new OscillatorNode();
                var id=GLNodeId.random();
                workspace.workspace().currentGraph().edit("Oscillator",e->
                        e.addNode(new GLGraphNode(id,definition.registration().id(),definition.defaults())));
                var compile=workspace.driverConfigurationCompiler();
                var address=new MidiDrivers.Address("",id,"waveform");
                var choice=GLNodeValue.of("square");
                var encoded=worker.submit(()->compile.apply(Map.of(address,choice)));
                workspace.setNodeProperty(id,OscillatorNode.WAVEFORM,choice);
                assertEquals(workspace.audioGraph(),encoded.get(10,java.util.concurrent.TimeUnit.SECONDS));
            }catch(Exception e){throw new AssertionError(e);}});
        }finally{worker.shutdownNow();}
    }
    @Test void groupDriverRoutesToTheFlattenedNumericInput()throws Exception{
        SwingUtilities.invokeAndWait(()->{try(var workspace=new WorkspaceController()){
            workspace.openDocument("Group",GroupUnitsTest.document(false));
            var drivers=MidiDrivers.of(workspace);
            String property=GroupUnits.key("Pitch");
            var address=new MidiDrivers.Address("",GroupUnitsTest.GROUP,property);
            drivers.assignDriver(address,binding(false));
            var destinations=new HashMap<String,List<ControlMetadata.Destination>>();
            ControlMetadata.DRIVER_DESTINATIONS.set(destinations);
            try{workspace.audioGraph();}finally{ControlMetadata.DRIVER_DESTINATIONS.remove();}
            var routed=destinations.get(ControlMetadata.driverOrigin("easyknack.root",address.node(),property));
            assertNotNull(routed);
            assertFalse(routed.isEmpty());
            assertEquals(440.,routed.get(0).convert().applyAsDouble(440.),1e-8);
        }});
    }
    @Test void sensorArgumentsPublishTogether()throws Exception{
        SwingUtilities.invokeAndWait(()->{try(var workspace=new WorkspaceController()){
            var definition=new ValueNode();
            var x=GLNodeId.random();var y=GLNodeId.random();
            var graph=workspace.workspace().currentGraph();
            graph.edit("Sensor controls",e->{
                e.addNode(new GLGraphNode(x,definition.registration().id(),definition.defaults()));
                e.addNode(new GLGraphNode(y,definition.registration().id(),definition.defaults()));
            });
            var drivers=MidiDrivers.of(workspace);
            var first=new OscDriverBinding(ENDPOINT,"","/pad",0,-1,1,true,true,binding(true).mapping(),.5,false,null);
            drivers.assignDriver(new MidiDrivers.Address("",x,"value"),first);
            drivers.assignDriver(new MidiDrivers.Address("",y,"value"),binding(true));
            var observed=new ArrayList<GLNodeGraphSnapshot>();
            graph.addListener((source,change)->observed.add(change.after()));
            drivers.osc.accept(new OscInput.Event(ENDPOINT,"127.0.0.1",new OscInput.Message("/pad",List.of(.2,.3)),System.nanoTime()));
            assertEquals(1,observed.size());
            assertEquals(.2,MidiDriversTest.value(workspace,x,"value"));
            assertEquals(.3,MidiDriversTest.value(workspace,y,"value"));
        }});
    }
    @Test void bindingsValidateAndKeepDoublePrecision(){
        var b=binding(false);assertEquals(b,DriverBinding.read(b.value()));assertEquals(.5,b.normalized(0));assertEquals(1,b.normalized(2));assertEquals(0,b.normalized(-2));
        assertNull(OscDriverBinding.number(Double.NaN));assertNull(OscDriverBinding.number("0.5"));assertEquals(1,OscDriverBinding.number(true));
        assertThrows(IllegalArgumentException.class,()->new OscDriverBinding(ENDPOINT,"","/x",0,1,1,false,true,b.mapping(),.5,false,null));
    }
    @Test void monitorUpdatesRowsFiltersAndBoundsInventory(){
        var monitor=new OscMonitor();monitor.accept(event(.123456789012));var row=monitor.rows("").get(1);monitor.accept(event(.8));
        assertSame(row,monitor.rows("/pad").get(1));assertEquals(.123456789012,row.minimum);assertEquals(.8,row.maximum);assertEquals(2,row.count);assertTrue(monitor.rows("absent").isEmpty());
        for(int i=0;i<600;i++)monitor.accept(new OscInput.Event(ENDPOINT,"127.0.0.1",new OscInput.Message("/x/"+i,List.of(i)),System.nanoTime()));assertEquals(256,monitor.rows("").size());
    }
    @Test void mapsWithoutUndoPreservesSnapshotHistoryAndRoundTrips()throws Exception {
        SwingUtilities.invokeAndWait(()->{try(var c=new WorkspaceController()){
            var d=new ValueNode();var id=GLNodeId.random();var graph=c.workspace().currentGraph();graph.edit("Value",e->e.addNode(new GLGraphNode(id,d.registration().id(),d.defaults())));
            var midi=MidiDrivers.of(c);var osc=midi.osc;var a=new MidiDrivers.Address("",id,"value");osc.assign(a,binding(false));assertNull(midi.binding(a));assertTrue(midi.bindings().isEmpty());
            c.history().reset();osc.accept(event(0.));assertEquals(550,MidiDriversTest.value(c,id,"value"));assertFalse(c.history().canUndo());assertTrue(c.history().isModified());
            var before=graph.snapshot();var other=GLNodeId.random();c.history().perform("Add",()->graph.edit("Add",e->e.addNode(new GLGraphNode(other,d.registration().id(),d.defaults()))),()->graph.replace("Snapshot",before));
            osc.accept(event(1.));c.history().undo();assertEquals(1000,MidiDriversTest.value(c,id,"value"));
            osc.assign(a,binding(true));osc.accept(event(.123456789012));assertEquals(.123456789012,MidiDriversTest.value(c,id,"value"));
            var bytes=new java.io.ByteArrayOutputStream();var codec=new KnackDocumentCodec();codec.write(c.snapshotDocument(),bytes);var restored=codec.read(new java.io.ByteArrayInputStream(bytes.toByteArray()),codec.currentSchemaVersion());
            c.openDocument("Restored",restored);assertEquals(binding(true),osc.binding(a));osc.accept(event(.7));assertEquals(.7,MidiDriversTest.value(c,id,"value"));
            midi.assign(a,MidiDriversTest.binding(true));assertNull(osc.binding(a));osc.accept(event(.1));assertEquals(.7,MidiDriversTest.value(c,id,"value"));
        }catch(Exception ex){throw new AssertionError(ex);}});
    }
    @Test void respectsConnectionsSenderArgumentAndFiniteValues()throws Exception {
        SwingUtilities.invokeAndWait(()->{try(var c=new WorkspaceController()){
            var d=new OscillatorNode();var id=GLNodeId.random();var source=GLNodeId.random();var graph=c.workspace().currentGraph();
            graph.edit("Nodes",e->{e.addNode(new GLGraphNode(id,d.registration().id(),d.defaults()));e.addNode(new GLGraphNode(source,new ValueNode().registration().id(),new ValueNode().defaults()));});
            var osc=MidiDrivers.of(c).osc;var a=new MidiDrivers.Address("",id,"frequency");osc.assign(a,binding(false));osc.accept(event(0));assertEquals(550,MidiDriversTest.value(c,id,"frequency"));
            var wrong=new OscInput.Event(ENDPOINT,"192.0.2.1",event(1).message(),0);osc.accept(wrong);osc.accept(event(Double.NaN));assertEquals(550,MidiDriversTest.value(c,id,"frequency"));
            var wire=new GLGraphConnection(GLNodeConnectionId.random(),new GLNodeEndpoint(source,"value-out"),new GLNodeEndpoint(id,"frequency"));graph.edit("Connect",e->e.addConnection(wire));osc.accept(event(1));assertEquals(550,MidiDriversTest.value(c,id,"frequency"));
            graph.edit("Disconnect",e->e.removeConnection(wire.id()));osc.accept(event(1));assertEquals(1000,MidiDriversTest.value(c,id,"frequency"));
        }});
    }
    @Test void preservesTriggerEdgesAndOscInterpolationHasNoMidiDevice()throws Exception {
        SwingUtilities.invokeAndWait(()->{try(var c=new WorkspaceController()){
            var d=new OscillatorNode();var id=GLNodeId.random();c.workspace().currentGraph().edit("Osc",e->e.addNode(new GLGraphNode(id,d.registration().id(),d.defaults())));
            var osc=MidiDrivers.of(c).osc;osc.assign(new MidiDrivers.Address("",id,"reset"),binding(false));int[] count={0};ManualTriggers.receiver(t->count[0]++);
            osc.accept(event(1));osc.accept(event(1));osc.accept(event(-1));osc.accept(event(1));assertEquals(2,count[0]);
            osc.assign(new MidiDrivers.Address("",id,"frequency"),binding(false));
            try(var scope=ControlMetadata.use(ControlInterpolationSettings.DEFAULT)){
                var graph=ControlInterpolationTest.graph(d,Map.of(MidiDriverBinding.key("frequency"),binding(false).value()));String encoded=AudioGraphEncoder.encode(graph);assertTrue(encoded.contains("0 1 8.0 35.0"),encoded);assertFalse(encoded.contains("LUT"));
            }
        }finally{ManualTriggers.receiver(t->{});}});
    }
    @Test void groupTargetsAndDisabledAssignmentsRetainTheirConfiguration()throws Exception {
        SwingUtilities.invokeAndWait(()->{try(var c=new WorkspaceController()){
            c.openDocument("Group",GroupUnitsTest.document(false));var osc=MidiDrivers.of(c).osc;
            var a=new MidiDrivers.Address("",GroupUnitsTest.GROUP,GroupUnits.key("Pitch"));osc.assign(a,binding(false));osc.accept(event(0));assertEquals(550,MidiDriversTest.value(c,GroupUnitsTest.GROUP,a.property()));assertTrue(c.audioGraph().startsWith("GRAPH"));
            var b=binding(false);var disabled=new OscDriverBinding(b.endpoint(),b.sender(),b.address(),b.argument(),b.inputMin(),b.inputMax(),b.direct(),false,b.mapping(),b.threshold(),b.toggle(),b.interpolation());
            osc.assign(a,disabled);osc.accept(event(1));assertEquals(550,MidiDriversTest.value(c,GroupUnitsTest.GROUP,a.property()));assertEquals(disabled,osc.binding(a));
            c.history().undo();assertEquals(b,osc.binding(a));osc.accept(event(1));assertEquals(1000,MidiDriversTest.value(c,GroupUnitsTest.GROUP,a.property()));
        }});
    }
    @Test void settingsApplyExplicitlyAndCanSwitchBetweenTransports()throws Exception {
        SwingUtilities.invokeAndWait(()->{
            var values=new ArrayList<GLNodeValue>();var target=GLDriverTarget.number(()->.5,v->{},0,2000,false);
            var panel=new DriverSettingsPanel(binding(false).value(),target,values::add,true);
            assertTrue(values.isEmpty());
            assertTrue(panel.apply());assertEquals(1,values.size());
            var saved=DriverBinding.read(values.get(0));assertEquals(binding(false).mapping(),saved.mapping());assertEquals(8,saved.interpolation().minimumMs());assertEquals(35,saved.interpolation().maximumMs());assertFalse(saved.interpolation().buffered());assertFalse(saved.interpolation().smoothing());
            panel.update(MidiDriversTest.binding(true).value());assertEquals("MIDI",panel.source.getSelectedItem());
            panel.update(binding(false).value());assertEquals("OSC",panel.source.getSelectedItem());panel.close();
        });
    }
    @Test @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="easyknack.test.gl",matches="true")
    void monitorAndMappingRender()throws Exception {
        SwingUtilities.invokeAndWait(()->{try(var c=new WorkspaceController()){
            var d=new OscillatorNode();var id=GLNodeId.random();c.workspace().currentGraph().edit("Osc",e->e.addNode(new GLGraphNode(id,d.registration().id(),d.defaults())));
            var osc=MidiDrivers.of(c).osc;var a=new MidiDrivers.Address("",id,"frequency");
            try(var panel=new OscMonitorPanel(osc,a)){
                GroupEditingTest.descendants(panel).filter(GLNumberSpinner.class::isInstance).map(GLNumberSpinner.class::cast).findFirst().orElseThrow().setValue(ENDPOINT.port());
                osc.accept(event(.75));panel.refresh();
                panel.setGLTheme(ApplicationTheme.current().theme());panel.setBounds(0,0,1000,720);
                var image=GraphImageExport.renderPixels(panel,1000,720,1000,720,false);
                javax.imageio.ImageIO.write(image,"png",new java.io.File("target/osc-monitor-ui.png"));
            }
            var panel=new OscDriverSettingsPanel(binding(false),GLDriverTarget.number(()->440,v->{},20,20000,false),v->{},true);
            int height=(int)panel.getPreferredGLSize().height();panel.setGLTheme(ApplicationTheme.current().theme());panel.setBounds(0,0,580,height);
            var image=GraphImageExport.renderPixels(panel,580,height,580,height,false);javax.imageio.ImageIO.write(image,"png",new java.io.File("target/osc-mapping-ui.png"));
        }catch(Exception ex){throw new AssertionError(ex);}});
    }
}
