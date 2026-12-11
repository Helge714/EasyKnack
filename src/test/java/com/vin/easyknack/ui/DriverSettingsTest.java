package com.vin.easyknack.ui;

import com.vin.easyknack.audio.*;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.model.*;
import com.vingame.glswing.ui.*;
import java.util.*;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DriverSettingsTest {
    private static DriverControlSettings control(DriverControlSettings.Mode mode){return new DriverControlSettings(20,100,true,false,mode,70,50,Map.of());}
    private static MidiDriverBinding midi(DriverControlSettings c){return new MidiDriverBinding("1","Keyboard",0,7,true,new GLDriverMapping(100,900,false,false,false),false,64,null,c);}
    private static OscDriverBinding osc(DriverControlSettings c){return new OscDriverBinding(OscDriversTest.ENDPOINT,"","/test",0,c.fromMin(),c.fromMax(),c.direct(),c.enabled(),midi(c).mapping(),.5,false,null,c);}
    @Test void outputClampCanExtrapolateIndependentlyAndSurvivesPersistence(){
        var settings=new DriverControlSettings(20,100,true,false,DriverControlSettings.Mode.RANGE,70,50,Map.of(),true,false);
        for(var binding:List.of(midi(settings),osc(settings))){
            var restored=DriverBinding.read(binding.value());
            assertEquals(100,restored.mapRaw(0));
            assertEquals(1100,restored.mapRaw(120));
        }
    }
    @Test void automaticResetRestoresMathOperandAndFollowsTheOperation()throws Exception{
        SwingUtilities.invokeAndWait(()->{try(var workspace=new WorkspaceController()){
            var math=new MathNode();var id=GLNodeId.random();
            var graph=workspace.workspace().currentGraph();
            graph.edit("Math",e->e.addNode(new GLGraphNode(id,math.registration().id(),math.defaults())));
            workspace.setNodeProperty(id,new PropertyId("operation"),GLNodeValue.of("multiply"));
            workspace.setNodeProperty(id,new PropertyId("b"),GLNodeValue.of(3.));
            workspace.setNodeProperty(id,new PropertyId(GLGraphNode.AUTOMATIC_PREFIX+"b"),GLNodeValue.of(true));
            assertTrue(graph.snapshot().findNode(id).orElseThrow().isPropertyAutomatic("b"));
            workspace.setNodeProperty(id,new PropertyId("operation"),GLNodeValue.of("power"));
            assertEquals(2.,MidiDriversTest.value(workspace,id,"b"));
        }});
    }
    @Test void bothTransportsShareRangesAndPersistActivation(){
        var c=control(DriverControlSettings.Mode.RANGE);
        for(var b:List.of(midi(c),osc(c))){
            assertEquals(b,DriverBinding.read(b.value()));assertEquals(500,b.mapRaw(60));assertEquals(100,b.mapRaw(0));assertEquals(900,b.mapRaw(127));
            var disabled=b.withEnabled(false);assertFalse(DriverBinding.read(disabled.value()).enabled());
            double[] value={400};var target=GLDriverTarget.number(()->value[0],v->value[0]=v,0,1000,false);var runtime=new DriverRuntime();
            runtime.accept(disabled,100,target,List.of());assertEquals(400,value[0]);runtime.accept(b,60,target,List.of());assertEquals(500,value[0]);
        }
    }
    @Test void gatesTogglesAndPulsesUseHysteresis(){
        for(boolean useOsc:List.of(false,true))for(var mode:List.of(DriverControlSettings.Mode.GATE,DriverControlSettings.Mode.TOGGLE,DriverControlSettings.Mode.PULSE)){
            var c=control(mode);DriverBinding binding=useOsc?osc(c):midi(c);double[] value={0};int[] pulses={0};var runtime=new DriverRuntime();
            var target=mode==DriverControlSettings.Mode.PULSE?GLDriverTarget.action(()->pulses[0]++):GLDriverTarget.toggle(()->value[0],v->value[0]=v);
            for(double raw:new double[]{80,60,75})runtime.accept(binding,raw,target,List.of());
            if(mode==DriverControlSettings.Mode.PULSE)assertEquals(1,pulses[0]);else assertEquals(1,value[0]);
            runtime.accept(binding,40,target,List.of());runtime.accept(binding,80,target,List.of());
            if(mode==DriverControlSettings.Mode.PULSE)assertEquals(2,pulses[0]);else assertEquals(mode==DriverControlSettings.Mode.TOGGLE?0:1,value[0]);
        }
    }
    @Test void exactChoicesFollowStableIdsAndAdvanceOnlyOncePerEdge(){
        var choices=List.of(new DriverChoices.Choice("b","B"),new DriverChoices.Choice("a","A"));
        var c=new DriverControlSettings(0,127,true,false,DriverControlSettings.Mode.EXACT,70,50,Map.of("a",9.,"b",17.));
        double[] value={0};var target=GLDriverTarget.choice(()->value[0],v->value[0]=v,()->2);var runtime=new DriverRuntime();
        runtime.accept(midi(c),9,target,choices);assertEquals(1,value[0]);runtime.accept(midi(c),12,target,choices);assertEquals(1,value[0]);
        runtime.accept(midi(c),17,target,choices);assertEquals(0,value[0]);
        var advance=midi(control(DriverControlSettings.Mode.ADVANCE));runtime.accept(advance,80,target,choices);runtime.accept(advance,80,target,choices);assertEquals(1,value[0]);
        runtime.accept(advance,40,target,choices);runtime.accept(advance,80,target,choices);assertEquals(0,value[0]);
    }
    @Test void discoveryExpiresCommandsAndEvictsLeastRecentlyReceived(){
        long[] now={1};var monitor=new OscMonitor(()->now[0]);
        java.util.function.Consumer<String> send=address->monitor.accept(new OscInput.Event(OscDriversTest.ENDPOINT,"127.0.0.1",new OscInput.Message(address,List.of(1,2)),now[0]++));
        for(int i=0;i<256;i++)send.accept("/"+i);send.accept("/0");send.accept("/new");
        assertEquals(512,monitor.rows("").size());assertTrue(monitor.rows("").stream().anyMatch(r->r.key.address().equals("/0")));assertFalse(monitor.rows("").stream().anyMatch(r->r.key.address().equals("/1")));
        now[0]+=OscMonitor.TTL+1;assertTrue(monitor.rows("").isEmpty());
        assertEquals("/test",osc(control(DriverControlSettings.Mode.RANGE)).address());
    }
    @Test void learnOnlyChangesDraftAndDefaultsCollapseCustomControls()throws Exception{
        SwingUtilities.invokeAndWait(()->{
            var writes=new ArrayList<GLNodeValue>();var target=GLDriverTarget.number(()->0,v->{},0,1000,false);
            try(var panel=new DriverSettingsPanel(midi(control(DriverControlSettings.Mode.RANGE)).value(),target,writes::add,true)){
                panel.setBounds(0,0,560,1200);assertTrue(panel.defaults.isSelected());assertFalse(panel.bufferMs.isVisible());
                panel.defaults.doClick();assertTrue(panel.bufferMs.isVisible());
                panel.learn.doClick();MidiDriverInput.publish(List.of(new MidiDriverInput.Event("1",0xb2|14<<8|99<<16)));
                assertEquals(3,panel.channel.getValue());assertEquals(14,panel.number.getValue());assertTrue(writes.isEmpty());
                assertTrue(panel.apply());assertEquals(1,writes.size());assertEquals(14,((MidiDriverBinding)DriverBinding.read(writes.get(0))).number());
                panel.source.setSelectedItem("OSC");panel.command.text.setText("/offline");OscMonitor.shared().clear();assertEquals("/offline",((OscDriverBinding)panel.draft()).address());
                assertEquals(0,panel.fromMin.getValue());assertEquals(1,panel.fromMax.getValue());
            }
        });
    }
    @Test void exactMidiChoiceSurvivesAFollowingUnmatchedCc()throws Exception{
        SwingUtilities.invokeAndWait(()->{try(var workspace=new WorkspaceController()){
            var definition=new OscillatorNode();var id=GLNodeId.random();workspace.workspace().currentGraph().edit("Oscillator",e->e.addNode(new GLGraphNode(id,definition.registration().id(),definition.defaults())));
            var drivers=MidiDrivers.of(workspace);var address=new MidiDrivers.Address("",id,"waveform");var choices=DriverChoices.of(drivers.spec(address).editor());
            String choice=choices.get(1).id();var c=new DriverControlSettings(0,127,true,false,DriverControlSettings.Mode.EXACT,70,50,Map.of(choice,9.));drivers.assignDriver(address,midi(c));
            MidiDriversTest.send(drivers,MidiDriversTest.cc(9),MidiDriversTest.cc(12));assertEquals(choice,workspace.workspace().currentGraph().snapshot().findNode(id).orElseThrow().properties().get("waveform").toJavaValue());
        }});
    }
    @Test void savingNetworkScopeRetriesAReceiverBlockedByThePreviousAssignment()throws Exception{
        int port;try(var socket=new java.net.DatagramSocket(0)){port=socket.getLocalPort();}final int selectedPort=port;
        SwingUtilities.invokeAndWait(()->{try(var workspace=new WorkspaceController()){
            var definition=new ValueNode();var id=GLNodeId.random();workspace.workspace().currentGraph().edit("Value",e->e.addNode(new GLGraphNode(id,definition.registration().id(),definition.defaults())));
            var drivers=MidiDrivers.of(workspace);var address=new MidiDrivers.Address("",id,"value");var map=new GLDriverMapping(0,1,false,false,false);
            var local=new OscInput.Endpoint("127.0.0.1",selectedPort);var network=new OscInput.Endpoint("0.0.0.0",selectedPort);
            drivers.assignDriver(address,new OscDriverBinding(local,"","/test",0,0,1,false,true,map,.5,false,null));
            try(var preview=OscInput.subscribe(network,event->{})){
                assertFalse(preview.error().isEmpty());
                drivers.assignDriver(address,new OscDriverBinding(network,"","/test",0,0,1,false,true,map,.5,false,null));
                assertEquals("",preview.error());
            }
        }});
    }
    @Test void contextMenuFollowsAssignmentAndActivation()throws Exception{
        SwingUtilities.invokeAndWait(()->{try(var workspace=new WorkspaceController()){
            var definition=new ValueNode();var id=GLNodeId.random();workspace.workspace().currentGraph().edit("Value",e->e.addNode(new GLGraphNode(id,definition.registration().id(),definition.defaults())));
            var drivers=MidiDrivers.of(workspace);var address=new MidiDrivers.Address("",id,"value");var parent=new com.vingame.glswing.component.GLContainer(){protected void record(com.vingame.glswing.rendering.GLContext2D c){}};
            assertEquals(AppText.text("driver.add"),drivers.contextEntry(address,parent).getSubMenu().getItems().get(0).getText());
            for(var binding:List.of(midi(control(DriverControlSettings.Mode.RANGE)),osc(control(DriverControlSettings.Mode.RANGE)))){
                drivers.assignDriver(address,binding);var entry=drivers.contextEntry(address,parent);assertEquals("Driver",entry.getText());
                var items=entry.getSubMenu().getItems();assertEquals(List.of(AppText.text("driver.manage"),AppText.text("driver.deactivate"),AppText.text("driver.delete"),AppText.text("driver.copy"),AppText.text("driver.paste")),items.stream().map(GLMenuItem::getText).toList());
                items.get(1).doClick();assertFalse(drivers.driverBinding(address).enabled());
                var active=drivers.contextEntry(address,parent).getSubMenu().getItems().get(1);assertEquals(AppText.text("driver.activate"),active.getText());active.doClick();assertTrue(drivers.driverBinding(address).enabled());
                items.get(3).doClick();
                drivers.contextEntry(address,parent).getSubMenu().getItems().get(2).doClick();
                assertNull(drivers.driverBinding(address));
                var paste=drivers.contextEntry(address,parent).getSubMenu().getItems().get(1);
                assertTrue(paste.isEnabled());paste.doClick();
                assertEquals(binding.controls(),drivers.driverBinding(address).controls());
                workspace.history().undo();assertNull(drivers.driverBinding(address));
            }
        }});
    }
    @Test void disabledMidiStopsUiAndNativeTapAndCanBeUndone()throws Exception{
        SwingUtilities.invokeAndWait(()->{try(var workspace=new WorkspaceController()){
            var definition=new OscillatorNode();var id=GLNodeId.random();workspace.workspace().currentGraph().edit("Oscillator",e->e.addNode(new GLGraphNode(id,definition.registration().id(),definition.defaults())));
            var drivers=MidiDrivers.of(workspace);var address=new MidiDrivers.Address("",id,"frequency");var binding=midi(control(DriverControlSettings.Mode.RANGE));drivers.assignDriver(address,binding);
            MidiDriversTest.send(drivers,MidiDriversTest.cc(60));assertEquals(500,MidiDriversTest.value(workspace,id,"frequency"));
            drivers.assignDriver(address,binding.withEnabled(false));MidiDriversTest.send(drivers,MidiDriversTest.cc(100));assertEquals(500,MidiDriversTest.value(workspace,id,"frequency"));
            var graph=ControlInterpolationTest.graph(definition,Map.of(MidiDriverBinding.key("frequency"),binding.withEnabled(false).value()));
            try(var scope=ControlMetadata.use(ControlInterpolationSettings.DEFAULT)){assertFalse(AudioGraphEncoder.encode(graph).contains("LUT"));}
            workspace.history().undo();assertTrue(drivers.driverBinding(address).enabled());MidiDriversTest.send(drivers,MidiDriversTest.cc(100));assertEquals(900,MidiDriversTest.value(workspace,id,"frequency"));
            drivers.assignDriver(address,null);assertNull(drivers.driverBinding(address));workspace.history().undo();assertNotNull(drivers.driverBinding(address));
        }});
    }
}
