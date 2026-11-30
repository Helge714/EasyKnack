package com.vin.easyknack.ui;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.composite.*;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.model.*;
import com.vingame.glswing.node.binding.GLNodeEditorViewState;
class PortEditorExportTest {
    static CoupledEditorExportTest.Fixture vector(){
        var def=new VectorSeparateNode();var id=GLNodeId.random();var graph=new GLNodeGraph();graph.edit("Separate",e->e.addNode(new GLGraphNode(id,def.registration().id(),def.defaults())));
        var endpoint=new GLNodeEndpoint(id,"vector");var p=new GLCompositePortMapping(GLNodePortDescriptor.input("Position",SignalCategory.VECTOR.valueTypeId(),false,1),endpoint);var ports=new ArrayList<GLCompositePortMapping>();ports.add(p);ports.add(new GLCompositePortMapping(GLNodePortDescriptor.output("X",SignalCategory.VALUE.valueTypeId()),new GLNodeEndpoint(id,"x")));
        var d=new GLCompositeNodeDescriptor("test.vector.port","test.vector.port.asset",1,ports);var a=new GLNodeGraphAsset(d.assetId(),1,GLNodeGraphAssetKind.COMPOSITE,graph.snapshot(),GLNodeEditorViewState.empty(),Map.of(),d);var registry=new GLCompositeGraphRegistry();registry.registerAsset(a);ports.set(0,GroupEditorCopies.copy(p,endpoint,a,registry));a=GroupInputs.descriptor(a,new GLCompositeNodeDescriptor(d.nodeTypeId(),d.assetId(),1,ports));var doc=GroupAuthoringTest.document(a,VectorEditor.value(2,3,4,UnitFormat.CENTIMETRE));return new CoupledEditorExportTest.Fixture(doc,doc.root().graph().nodes().get(0));
    }
    @Test void connectedVectorEditorIsExportedWithItsUnits()throws Exception{
        var f=vector();var export=GroupSourceExporter.create(f.document(),f.instance());var definition=GroupBakeTest.definition(export);var row=definition.layout(new NodeState(definition.defaults())).rows().stream().filter(r->r.id().equals("input_0")).findFirst().orElseThrow();assertEquals(UnitFormat.CENTIMETRE,assertInstanceOf(VectorEditor.class,row.editor()).formats().initial());assertEquals(3,definition.processor().contract().vectorFields(new PropertyId("input_0")).size());
        var changed=f.instance().withExplicitProperty(GroupUnits.key("Position"),VectorEditor.value(7,8,9,UnitFormat.METRE));var root=f.document().root();var doc=new GLNodeGraphDocument(new GLNodeGraphAsset(root.id(),root.version(),root.kind(),new GLNodeGraphSnapshot(root.graph().graphId(),root.graph().revision(),List.of(changed),List.of()),root.viewState()),f.document().embeddedAssets(),List.of());assertEquals(GroupBakes.key(f.document(),f.instance().id()),GroupBakes.key(doc,changed.id()));assertEquals(GroupSourceExporter.create(f.document(),f.instance(),true).files(),GroupSourceExporter.create(doc,changed,true).files());

    }
    @Test void unconfiguredVectorPortInheritsEditorButExplicitNoneIsPreserved()throws Exception{
        for(boolean explicitNone:List.of(false,true)){
            var fixture=vector();var original=fixture.document().embeddedAssets().values().iterator().next();var d=original.compositeDescriptor();
            var mappings=d.portMappings().stream().map(p->p.publicPort().direction()==GLPortDirection.INPUT?new GLCompositePortMapping(p.publicPort(),p.internalEndpoint(),new GLCompositePortPresentation(GLNodeInputEditorRegistry.NONE,true,explicitNone?Map.of(GroupInputSettings.MODE,GLNodeValue.of("NONE")):Map.of())):p).toList();
            var asset=GroupInputs.descriptor(original,new GLCompositeNodeDescriptor(d.nodeTypeId(),d.assetId(),d.minimumAssetVersion(),mappings,d.properties(),d.propertyMappings()));
            var document=new GLNodeGraphDocument(fixture.document().root(),Map.of(asset.id(),asset),List.of());var definition=GroupBakeTest.definition(GroupSourceExporter.create(document,fixture.instance()));
            var input=definition.layout(new NodeState(definition.defaults())).rows().stream().filter(r->r.kind()==NodeBuilder.RowKind.INPUT).findFirst().orElseThrow();
            if(explicitNone)assertNull(input.editor());else{
                assertInstanceOf(VectorEditor.class,input.editor());
                javax.swing.SwingUtilities.invokeAndWait(()->{var model=new GLGraphNode(GLNodeId.random(),definition.registration().id(),definition.defaults());var view=definition.createView(new NodeViewContext((id,key,value)->{},new com.vingame.glswing.history.GLHistoryManager()),model);assertTrue(view.getContents().stream().anyMatch(com.vingame.glswing.ui.GLSliderGroup.class::isInstance));});
            }
        }
    }
    @Test void vectorEditorLookupWithoutAnOpenGroupKeepsThePort(){
        var port=new GLCompositePortMapping(GLNodePortDescriptor.input("Position",SignalCategory.VECTOR.valueTypeId(),false,1),new GLNodeEndpoint(GLNodeId.random(),"vector"));
        assertSame(port,GroupVectorEditors.withDefaultEditor(port,null,new GLCompositeGraphRegistry()));
    }
    @Test void receiverTravelCheckboxCanBeBaked(){var f=CoupledEditorExportTest.fixture(new SpatialReceiverNode(),SpatialReceiverNode.PROPAGATION.value(),GLNodeValue.of(1.));assertDoesNotThrow(()->GroupSourceExporter.create(f.document(),f.instance(),true));}
    @Test @EnabledIfSystemProperty(named="easyknack.test.pluginSource",matches=".+")
    void installedSourceRetainsVectorEditorsAndExportsTravelCheckbox()throws Exception{
        for(String source:System.getProperty("easyknack.test.pluginSource").split(";")){
            var codec=new com.vin.easyknack.document.KnackDocumentCodec();GLNodeGraphDocument doc;try(var in=Files.newInputStream(Path.of(source))){doc=codec.read(in,codec.currentSchemaVersion());}
            for(var node:doc.root().graph().nodes())if(doc.embeddedAssets().values().stream().anyMatch(asset->asset.compositeDescriptor()!=null&&asset.compositeDescriptor().nodeTypeId().equals(node.typeId()))){
                var export=GroupSourceExporter.create(doc,node);var definition=GroupBakeTest.definition(export);var vectors=definition.layout(new NodeState(definition.defaults())).rows().stream().filter(row->row.kind()==NodeBuilder.RowKind.INPUT&&row.dataType()==PortDataType.VECTOR).toList();
                assertFalse(vectors.isEmpty());assertTrue(vectors.stream().allMatch(row->row.editor() instanceof VectorEditor));export.write(Path.of("target/"+export.className()+"-fixed.knackplugin"));
            }
        }
    }
    @Test @EnabledIfSystemProperty(named="easyknack.test.audio",matches="true")
    void receiverPositionKeepsSampleRateAcrossPluginBoundary()throws Exception{
        var receiver=new SpatialReceiverNode();var id=GLNodeId.random();var graph=new GLNodeGraph();var state=new HashMap<>(receiver.defaults());state.put("mode",GLNodeValue.of("mono"));state.put("propagation",GLNodeValue.of(true));graph.edit("Receiver",e->e.addNode(new GLGraphNode(id,receiver.registration().id(),state)));
        var endpoint=new GLNodeEndpoint(id,"source");var input=new GLCompositePortMapping(GLNodePortDescriptor.input("Position",SignalCategory.VECTOR.valueTypeId(),false,1),endpoint);
        var d=new GLCompositeNodeDescriptor("test.receiver.motion","test.receiver.motion.asset",1,List.of(input,new GLCompositePortMapping(GLNodePortDescriptor.output("Distance",SignalCategory.VALUE.valueTypeId()),new GLNodeEndpoint(id,"distance"))));
        var asset=new GLNodeGraphAsset(d.assetId(),1,GLNodeGraphAssetKind.COMPOSITE,graph.snapshot(),GLNodeEditorViewState.empty(),Map.of(),d);var groups=new GLCompositeGraphRegistry();groups.registerAsset(asset);
        input=GroupEditorCopies.copy(input,endpoint,asset,groups);asset=GroupInputs.descriptor(asset,new GLCompositeNodeDescriptor(d.nodeTypeId(),d.assetId(),1,List.of(input,d.portMappings().get(1))));
        var document=GroupAuthoringTest.document(asset,VectorEditor.value(0,0,1,UnitFormat.METRE));var export=GroupSourceExporter.create(document,document.root().graph().nodes().get(0));
        var dir=Files.createTempDirectory(Path.of("target"),"receiver-plugin-motion-").toAbsolutePath();Files.writeString(dir.resolve(export.className()+".hpp"),export.files().get("native/"+export.className()+".hpp"));var defs=new ArrayList<BasicNode>(NodeRegistry.builtinDefinitions());defs.add(export.definition());Files.writeString(dir.resolve("ParameterContracts.hpp"),NativeContractGenerator.generate(defs));String payload="!"+NativeContractGenerator.fingerprint(export.definition())+" "+export.definition().encode(new NodeState(export.definition().defaults()),p->-1);
        String cpp="#include \""+export.className()+".hpp\"\n#include <cassert>\nusing namespace easyknack;int main(){"+export.className()+" node;std::istringstream in(\""+payload+"\");node.configure(in);node.prepare(48000,256);std::array<float,256> out{},silence{};ProcessContext c{nullptr,1,out.data(),256,48000,silence.data(),256};VectorResource positions;positions.samples.resize(256);positions.count=256;for(int i=0;i<256;i++)positions.samples[i]={0,0,1.+i*.001};const DspResource* resources[]{&positions};char rates[]{'a'};c.resourceInputs=resources;c.sourceRates=rates;++manualTriggerEpoch;node.process(c);assert(std::abs(out[0]-1)<1e-5);assert(std::abs(out[128]-1.128)<1e-5);assert(std::abs(out[255]-1.255)<1e-5);rates[0]='c';++manualTriggerEpoch;node.process(c);assert(node.runtime->graph.nodes[node.runtime->outputs[0]].outputRate(0)=='c');for(float value:out)assert(std::abs(value-1)<1e-5);c.resourceInputs=nullptr;ControlInterpolation controls(\"1 34 1 5 50 1 0 0 7 0 1 0 0 0 0 -\");c.controls=&controls;controls.begin(256,48000);++manualTriggerEpoch;node.process(c);ControlInterpolation next(\"1 34 1 5 50 2 0 0 7 0 1 0 0 0 0 -\");controls.apply(next);controls.begin(256,48000);++manualTriggerEpoch;node.process(c);assert(out[128]>1.1&&out[128]<1.9);assert(std::abs(out[255]-2)<1e-5);node.runtime->inputPolicies[0]=\"c\";ControlInterpolation forced(\"1 34 1 5 50 3 0 0 7 0 1 0 0 0 0 -\");controls.apply(forced);controls.begin(256,48000);++manualTriggerEpoch;node.process(c);for(float value:out)assert(std::abs(value-2)<1e-5);}";
        Files.writeString(dir.resolve("test.cpp"),cpp);RateConverterTest.compileAndRun(dir.resolve("test.cpp"),dir.resolve("test.exe"),dir);
    }
    @Test @EnabledIfSystemProperty(named="easyknack.test.audio",matches="true")
    void receiverTravelCheckboxConfiguresBothNativeReceivers()throws Exception{
        var f=CoupledEditorExportTest.fixture(new SpatialReceiverNode(),SpatialReceiverNode.PROPAGATION.value(),com.vingame.glswing.node.model.GLNodeValue.of(1.));var export=GroupSourceExporter.create(f.document(),f.instance(),true);var dir=Files.createTempDirectory(Path.of("target"),"travel-checkbox-").toAbsolutePath();Files.writeString(dir.resolve(export.className()+".hpp"),export.files().get("native/"+export.className()+".hpp"));var defs=new ArrayList<BasicNode>(NodeRegistry.builtinDefinitions());defs.add(export.definition());Files.writeString(dir.resolve("ParameterContracts.hpp"),NativeContractGenerator.generate(defs));var values=new HashMap<>(export.definition().defaults());values.put("editor_0",com.vingame.glswing.node.model.GLNodeValue.of(1.));String payload="!"+NativeContractGenerator.fingerprint(export.definition())+" "+export.definition().encode(new NodeState(values),p->-1);
        String cpp="#include \""+export.className()+".hpp\"\n#include <cassert>\nusing namespace easyknack;int main(){"+export.className()+" node;std::istringstream in(\""+payload+"\");node.configure(in);node.prepare(48000,256);int count=0;for(auto& n:node.runtime->graph.nodes)if(n.processorId==\"spatialreceiver\"){assert(static_cast<SpatialReceiverNode&>(*n.processor).propagation);++count;}assert(count==2);}";Files.writeString(dir.resolve("test.cpp"),cpp);RateConverterTest.compileAndRun(dir.resolve("test.cpp"),dir.resolve("test.exe"),dir);
    }
    @Test @EnabledIfSystemProperty(named="easyknack.test.audio",matches="true")
    void nativeVectorFallbackYieldsToAConnectionAndReturnsWhenDisconnected()throws Exception{
        var f=vector();var export=GroupSourceExporter.create(f.document(),f.instance());var dir=Files.createTempDirectory(Path.of("target"),"vector-port-export-").toAbsolutePath();Files.writeString(dir.resolve(export.className()+".hpp"),export.files().get("native/"+export.className()+".hpp"));var defs=new ArrayList<BasicNode>(NodeRegistry.builtinDefinitions());defs.add(export.definition());Files.writeString(dir.resolve("ParameterContracts.hpp"),NativeContractGenerator.generate(defs));var values=new HashMap<>(export.definition().defaults());values.put("input_0",VectorEditor.value(7,8,9,UnitFormat.METRE));String payload="!"+NativeContractGenerator.fingerprint(export.definition())+" "+export.definition().encode(new NodeState(values),p->-1);
        String cpp="#include \""+export.className()+".hpp\"\n#include <cassert>\nusing namespace easyknack;int main(){"+export.className()+" node;std::istringstream in(\""+payload+"\");node.configure(in);node.prepare(48000,256);std::array<float,256> out{},silence{};ProcessContext c{nullptr,0,out.data(),256,48000,silence.data(),256};BakedInput legacy;std::istringstream old(\"0 6 0\");legacy.configure(old);legacy.prepare(48000,256);legacy.process(c);assert(!legacy.resourceOutput(0));++manualTriggerEpoch;node.process(c);assert(out[0]==7);VectorResource connected;connected.samples={Vector3{11,12,13}};connected.count=1;const DspResource* resources[]{&connected};c.resourceInputs=resources;c.inputCount=1;++manualTriggerEpoch;node.process(c);assert(out[0]==11);c.resourceInputs=nullptr;++manualTriggerEpoch;node.process(c);assert(out[0]==7);"+export.className()+" next;std::istringstream nextIn(\""+payload.replace("7.0 8.0 9.0","14.0 15.0 16.0")+"\");next.configure(nextIn);next.prepare(48000,256);node.applyParameters(next);++manualTriggerEpoch;node.process(c);assert(out[0]==14);}";Files.writeString(dir.resolve("test.cpp"),cpp);RateConverterTest.compileAndRun(dir.resolve("test.cpp"),dir.resolve("test.exe"),dir);
    }
}
