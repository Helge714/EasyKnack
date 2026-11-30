package com.vin.easyknack.ui;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.composite.*;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.model.*;
import org.junit.jupiter.api.Test;
class CoupledEditorExportTest {
 record Fixture(GLNodeGraphDocument document,GLGraphNode instance){}
 static Fixture fixture(BasicNode definition,String property,GLNodeValue value){
  var asset=GroupAuthoringTest.asset(definition,property);var d=asset.compositeDescriptor();var ports=new ArrayList<>(d.portMappings());
  var output=definition.layout(new NodeState(definition.defaults())).rows().stream().filter(r->r.kind()==NodeBuilder.RowKind.OUTPUT).findFirst().orElseThrow();
  for(int i=0;i<asset.graph().nodes().size();i++)ports.add(new GLCompositePortMapping(GLNodePortDescriptor.output("Out "+i,output.signal().valueTypeId()),new GLNodeEndpoint(asset.graph().nodes().get(i).id(),output.id())));
  asset=GroupInputs.descriptor(asset,new GLCompositeNodeDescriptor(d.nodeTypeId(),d.assetId(),1,ports,d.properties(),d.propertyMappings()));
  var document=GroupAuthoringTest.document(asset,value);return new Fixture(document,document.root().graph().nodes().get(0));
 }
 private static GLNodeGraphAsset nested(GLNodeGraphAsset child,int level,GLCompositeGraphRegistry groups){
  var graph=new GLNodeGraph();var instance=new GLGraphNode(GLNodeId.random(),child.compositeDescriptor().nodeTypeId(),Map.of());graph.edit("Child",e->e.addNode(instance));
  var control=new GLCompositePortMapping(GLNodePortDescriptor.input("Control",SignalCategory.VALUE.valueTypeId(),false,1),null);var ports=new ArrayList<GLCompositePortMapping>();ports.add(control);
  for(var port:child.compositeDescriptor().portMappings())if(port.publicPort().direction()==GLPortDirection.OUTPUT)ports.add(new GLCompositePortMapping(port.publicPort(),new GLNodeEndpoint(instance.id(),port.publicPort().id())));
  var d=new GLCompositeNodeDescriptor("test.export.nested."+level,"test.export.asset."+level,1,ports);
  var asset=new GLNodeGraphAsset(d.assetId(),1,GLNodeGraphAssetKind.COMPOSITE,graph.snapshot(),com.vingame.glswing.node.binding.GLNodeEditorViewState.empty(),Map.of(),d);groups.registerAsset(asset);
  ports.set(0,GroupEditorCopies.copy(control,new GLNodeEndpoint(instance.id(),GroupEditorCopies.groupProperty(child.compositeDescriptor().portMappings().get(0))),asset,groups));
  asset=GroupInputs.materialize(GroupInputs.descriptor(asset,new GLCompositeNodeDescriptor(d.nodeTypeId(),d.assetId(),1,ports)),groups);groups.replaceAsset(asset);return asset;
 }
 @Test void nestedCouplingsExportScalarCheckboxAndTrigger(){
  for(var entry:List.of(Map.entry(new CurveNode(),CurveNode.FROM_MIN.value()),Map.entry(new FilterNode(),"compensate"),Map.entry(new TriggerInputNode(),"trigger"),Map.entry(new VectorNode(),VectorNode.VALUE.value()))){
   var f=fixture(entry.getKey(),entry.getValue(),entry.getKey() instanceof VectorNode?VectorEditor.value(1,2,3,UnitFormat.METRE):GLNodeValue.of(0.));var child=f.document().embeddedAssets().values().iterator().next();
   var groups=new GLCompositeGraphRegistry();groups.registerAsset(child);
   var outer=nested(child,0,groups);var twice=nested(outer,1,groups);
   var graph=new GLNodeGraph();graph.edit("Root",e->e.addNode(new GLGraphNode(GLNodeId.random(),twice.compositeDescriptor().nodeTypeId(),Map.of())));
   var assets=new HashMap<String,GLNodeGraphAsset>();groups.assets().forEach(a->assets.put(a.id(),a));
   var doc=new GLNodeGraphDocument(new GLNodeGraphAsset("root",1,GLNodeGraphAssetKind.PROJECT,graph.snapshot(),com.vingame.glswing.node.binding.GLNodeEditorViewState.empty()),assets,List.of());
   var exported=GroupSourceExporter.create(doc,doc.root().graph().nodes().get(0));
   var editor=exported.definition().layout(new NodeState(exported.definition().defaults())).rows().stream().filter(r->r.id().equals("editor_0")).findFirst().orElseThrow().editor();
   if(entry.getKey() instanceof TriggerInputNode)assertEquals(2,assertInstanceOf(Editor.Trigger.class,editor).targets().size());
   else assertTrue(exported.files().get("native/"+exported.className()+".hpp").contains(entry.getKey() instanceof VectorNode?"p.editor_0_x_value":"p.editor_0_value"));
  }
 }
 @Test void existingBakeReceivesOuterParameterChangesWithoutRecompiling()throws Exception{
  for(boolean checkbox:List.of(false,true)){
   var f=fixture(checkbox?new FilterNode():new CurveNode(),checkbox?"compensate":CurveNode.FROM_MIN.value(),GLNodeValue.of(0.));
   var doc=new java.util.concurrent.atomic.AtomicReference<>(f.document());var calls=new java.util.concurrent.atomic.AtomicInteger();
   var definition=GroupBakeTest.definition(GroupSourceExporter.create(f.document(),f.instance(),true));
   var manager=new GroupBakes(doc::get,(files,progress)->{calls.incrementAndGet();return new com.vin.easyknack.plugins.PluginManager.Build(java.nio.file.Path.of("target/coupled-bake"),List.of(definition),Map.of(),false);},()->{});
   try{
    GroupBakeTest.edt(()->manager.bake(f.instance().id()));GroupBakeTest.waitFor(manager);
    var property=GroupUnits.key(f.document().embeddedAssets().values().iterator().next().compositeDescriptor().portMappings().get(0).publicPort().id());
    var graph=new GLNodeGraph(f.document().root().graph());var value=GLNodeValue.of(checkbox?1.:-5.);graph.edit("Value",e->e.setProperty(f.instance().id(),property,value));
    var root=f.document().root();doc.set(new GLNodeGraphDocument(new GLNodeGraphAsset(root.id(),root.version(),root.kind(),graph.snapshot(),root.viewState()),f.document().embeddedAssets(),List.of()));
    GroupBakeTest.edt(()->{manager.validate();assertTrue(manager.enabled(f.instance().id()));var applied=manager.apply(doc.get().root());assertEquals(value,applied.graph().findNode(f.instance().id()).orElseThrow().properties().get("editor_0"));});
    assertEquals(1,calls.get());
   }finally{GroupBakeTest.edt(manager::close);NodeRegistry.installPlugins(List.of());}
  }
 }
 @Test void vectorControlsRetainValuesUnitsAndBakeIdentity()throws Exception{
  var f=fixture(new VectorNode(),VectorNode.VALUE.value(),VectorEditor.value(1,-2,3,UnitFormat.CENTIMETRE));
  var export=GroupSourceExporter.create(f.document(),f.instance());var def=GroupBakeTest.definition(export);
  var row=def.layout(new NodeState(def.defaults())).rows().stream().filter(r->r.id().equals("editor_0")).findFirst().orElseThrow();
  var editor=assertInstanceOf(VectorEditor.class,row.editor());assertEquals(UnitFormat.CENTIMETRE,editor.formats().initial());assertEquals(VectorEditor.value(1,-2,3,UnitFormat.CENTIMETRE),editor.defaultValue());
  assertEquals(3,def.processor().contract().vectorFields(new PropertyId("editor_0")).size());
  var property=GroupUnits.key(f.document().embeddedAssets().values().iterator().next().compositeDescriptor().portMappings().get(0).publicPort().id());
  var graph=new GLNodeGraph(f.document().root().graph());var changed=VectorEditor.value(4,5,6,UnitFormat.METRE);graph.edit("Vector",e->e.setProperty(f.instance().id(),property,changed));var root=f.document().root();
  var doc=new GLNodeGraphDocument(new GLNodeGraphAsset(root.id(),root.version(),root.kind(),graph.snapshot(),root.viewState()),f.document().embeddedAssets(),List.of());assertEquals(GroupBakes.key(f.document(),f.instance().id()),GroupBakes.key(doc,f.instance().id()));
  var bakedDef=GroupBakeTest.definition(GroupSourceExporter.create(f.document(),f.instance(),true));
  var current=new java.util.concurrent.atomic.AtomicReference<>(f.document());var manager=new GroupBakes(current::get,(files,progress)->new com.vin.easyknack.plugins.PluginManager.Build(java.nio.file.Path.of("target/vector-bake"),List.of(bakedDef),Map.of(),false),()->{});
  try{GroupBakeTest.edt(()->manager.bake(f.instance().id()));GroupBakeTest.waitFor(manager);current.set(doc);GroupBakeTest.edt(()->{manager.validate();assertTrue(manager.enabled(f.instance().id()));assertEquals(changed,manager.apply(doc.root()).graph().findNode(f.instance().id()).orElseThrow().properties().get("editor_0"));});}
  finally{GroupBakeTest.edt(manager::close);NodeRegistry.installPlugins(List.of());}
 }
 @Test void scalarAndCheckboxStayEditableAndUseContractFieldLocations(){
  for(var entry:List.of(Map.entry(new CurveNode(),CurveNode.FROM_MIN.value()),Map.entry(new FilterNode(),"compensate"))){
   var f=fixture(entry.getKey(),entry.getValue(),GLNodeValue.of(entry.getKey() instanceof FilterNode?1.:-5.));
   for(boolean local:List.of(false,true)){
    var export=GroupSourceExporter.create(f.document(),f.instance(),local);var definition=export.definition();
    var row=definition.layout(new NodeState(definition.defaults())).rows().stream().filter(r->r.id().equals("editor_0")).findFirst().orElseThrow();
    assertEquals(NodeBuilder.RowKind.EDITOR,row.kind());
    assertTrue(definition.processor().contract().fields().stream().anyMatch(field->new PropertyId("editor_0").equals(field.id())));
    String cpp=export.files().get("native/"+export.className()+".hpp");assertTrue(cpp.contains("p.editor_0_value"),cpp);
    assertTrue(export.files().get("java/com/vin/easyknack/nodes/"+export.className()+".java").contains("editor_0"));
   }
  }
 }
 @Test void generatedJavaPreservesEditorKindsAndParameterContracts()throws Exception{
  for(var f:List.of(fixture(new CurveNode(),CurveNode.FROM_MIN.value(),GLNodeValue.of(-5.)),fixture(new FilterNode(),"compensate",GLNodeValue.of(1.)),fixture(new TriggerInputNode(),"trigger",GLNodeValue.of(0.)),fixture(new VectorNode(),VectorNode.VALUE.value(),VectorEditor.value(1,-2,3,UnitFormat.CENTIMETRE)))){
   var export=GroupSourceExporter.create(f.document(),f.instance());var dir=java.nio.file.Files.createTempDirectory(java.nio.file.Path.of("target"),"coupled-java-");
   var source=dir.resolve(export.className()+".java");java.nio.file.Files.writeString(source,export.files().get("java/com/vin/easyknack/nodes/"+export.className()+".java"));
   var errors=new java.io.ByteArrayOutputStream();assertEquals(0,javax.tools.ToolProvider.getSystemJavaCompiler().run(null,errors,errors,"-proc:none","-classpath",System.getProperty("java.class.path"),"-d",dir.toString(),source.toString()),errors.toString());
   try(var loader=new java.net.URLClassLoader(new java.net.URL[]{dir.toUri().toURL()},getClass().getClassLoader())){
    var loaded=(BasicNode)loader.loadClass("com.vin.easyknack.nodes."+export.className()).getConstructor().newInstance();
    assertEquals(NativeContractGenerator.fingerprint(export.definition()),NativeContractGenerator.fingerprint(loaded));
    assertEquals(export.definition().layout(new NodeState(export.definition().defaults())).rows().stream().filter(r->r.id().equals("editor_0")).findFirst().orElseThrow().editor(),loaded.layout(new NodeState(loaded.defaults())).rows().stream().filter(r->r.id().equals("editor_0")).findFirst().orElseThrow().editor());
   }
  }
 }
 @Test @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="easyknack.test.audio",matches="true")
 void nativeParametersUpdateEveryTargetAndTriggersFireExactlyOnce()throws Exception{
  var curve=fixture(new CurveNode(),CurveNode.FROM_MIN.value(),GLNodeValue.of(-5.));var filter=fixture(new FilterNode(),"compensate",GLNodeValue.of(1.));var trigger=fixture(new TriggerInputNode(),"trigger",GLNodeValue.of(0.));
  var vector=fixture(new VectorNode(),VectorNode.VALUE.value(),VectorEditor.value(1,-2,3,UnitFormat.METRE));
  var exports=List.of(GroupSourceExporter.create(curve.document(),curve.instance()),GroupSourceExporter.create(filter.document(),filter.instance()),GroupSourceExporter.create(trigger.document(),trigger.instance()),GroupSourceExporter.create(vector.document(),vector.instance()));
  var dir=java.nio.file.Files.createTempDirectory(java.nio.file.Path.of("target"),"coupled-native-").toAbsolutePath();
  var definitions=new ArrayList<BasicNode>(NodeRegistry.builtinDefinitions());var cpp=new StringBuilder("#include \"AudioGraph.hpp\"\n#include <cassert>\nusing namespace easyknack;\n");
  for(var export:exports){definitions.add(export.definition());java.nio.file.Files.writeString(dir.resolve(export.className()+".hpp"),export.files().get("native/"+export.className()+".hpp"));cpp.insert(0,"#include "+quote(export.className()+".hpp")+"\n");}
  java.nio.file.Files.writeString(dir.resolve("ParameterContracts.hpp"),NativeContractGenerator.generate(definitions));
  cpp.append("int main(){std::array<float,256> a{},b{},silence{};float* outputs[]{a.data(),b.data()};ProcessContext c{nullptr,0,a.data(),256,48000,silence.data(),256};c.outputs=outputs;c.outputCount=2;\n");
  var ce=exports.get(0);for(double value:new double[]{-5.,-1e-8}){
   var values=new HashMap<>(ce.definition().defaults());values.put("editor_0",GLNodeValue.of(value));
   cpp.append("{").append(ce.className()).append(" node;std::istringstream p(").append(quote(payload(ce.definition(),values))).append(");node.configure(p);node.prepare(48000,256);node.bindIdentity(\"curve\");++manualTriggerEpoch;node.process(c);assert(std::abs(a[0]-").append(-value/(1-value)).append(")<1e-7);assert(a[0]>0);assert(a[0]==b[0]);}\n");
  }
  var fe=exports.get(1);for(boolean enabled:List.of(false,true)){
   var values=new HashMap<>(fe.definition().defaults());values.put("editor_0",GLNodeValue.of(enabled?1.:0.));
   cpp.append("{").append(fe.className()).append(" node;std::istringstream p(").append(quote(payload(fe.definition(),values))).append(");node.configure(p);node.prepare(48000,256);int count=0;for(auto& n:node.runtime->graph.nodes)if(n.processorId==\"filter\"){assert(static_cast<FilterNode&>(*n.processor).compensate==").append(enabled).append(");++count;}assert(count==2);}\n");
  }
  var te=exports.get(2);var button=(Editor.Trigger)te.definition().layout(new NodeState(te.definition().defaults())).rows().stream().filter(r->r.id().equals("editor_0")).findFirst().orElseThrow().editor();
  cpp.append("{").append(te.className()).append(" node;std::istringstream p(").append(quote(payload(te.definition(),te.definition().defaults()))).append(");node.configure(p);node.prepare(48000,256);node.bindIdentity(\"event\");");
  for(var target:button.targets())cpp.append("submitManualTrigger(").append(quote("event/"+target)).append(");");
  cpp.append("++manualTriggerEpoch;node.process(c);for(int i:node.runtime->outputs)assert(node.runtime->graph.nodes[i].valueEvents[0][0].count==1);++manualTriggerEpoch;node.process(c);for(int i:node.runtime->outputs)assert(node.runtime->graph.nodes[i].valueEvents[0][0].count==0); }\n");
  var ve=exports.get(3);var vv=new HashMap<>(ve.definition().defaults());vv.put("editor_0",VectorEditor.value(1e-8,-2,3,UnitFormat.METRE));
  cpp.append("{").append(ve.className()).append(" node;std::istringstream p(").append(quote(payload(ve.definition(),vv))).append(");node.configure(p);node.prepare(48000,256);int count=0;for(auto& n:node.runtime->graph.nodes)if(n.processorId==\"vector\"){auto& v=static_cast<VectorNode&>(*n.processor).value;assert(std::abs(v[0]-1e-8)<1e-12);assert(v[1]==-2);assert(v[2]==3);++count;}assert(count==2);}}\n");
  var source=dir.resolve("test.cpp");java.nio.file.Files.writeString(source,cpp);RateConverterTest.compileAndRun(source,dir.resolve("test.exe"),dir);
 }
 private static String payload(BasicNode definition,Map<String,GLNodeValue> values){return "!"+NativeContractGenerator.fingerprint(definition)+" "+definition.encode(new NodeState(values),p->-1);}
 private static String quote(String text){return "\""+text.replace("\\","\\\\").replace("\"","\\\"")+"\"";}
 @Test void outerEditorChangesDoNotInvalidateTheCompiledDefinition()throws Exception{
  for(boolean checkbox:List.of(false,true)){
   var f=fixture(checkbox?new FilterNode():new CurveNode(),checkbox?"compensate":CurveNode.FROM_MIN.value(),GLNodeValue.of(checkbox?0.:-5.));
   var asset=f.document().embeddedAssets().values().iterator().next();var property=GroupUnits.key(asset.compositeDescriptor().portMappings().get(0).publicPort().id());
   var changed=f.instance().withExplicitProperty(property,GLNodeValue.of(checkbox?1.:-2.));
   var root=f.document().root();var graph=new GLNodeGraphSnapshot(root.graph().graphId(),root.graph().revision(),List.of(changed),root.graph().connections());
   var document=new GLNodeGraphDocument(new GLNodeGraphAsset(root.id(),root.version(),root.kind(),graph,root.viewState()),f.document().embeddedAssets(),List.of());
   assertEquals(GroupBakes.key(f.document(),f.instance().id()),GroupBakes.key(document,changed.id()));
   assertEquals(GroupSourceExporter.create(f.document(),f.instance(),true).files(),GroupSourceExporter.create(document,changed,true).files());
  }
 }
 @Test void copiedTriggerExportsBothTargetsWithoutAStoredParameter(){
  var f=fixture(new TriggerInputNode(),"trigger",GLNodeValue.of(0.));var export=GroupSourceExporter.create(f.document(),f.instance());
  var definition=export.definition();var row=definition.layout(new NodeState(definition.defaults())).rows().stream().filter(r->r.id().equals("editor_0")).findFirst().orElseThrow();
  var trigger=assertInstanceOf(Editor.Trigger.class,row.editor());assertEquals(2,trigger.targets().size());
  assertTrue(trigger.targets().stream().allMatch(p->p.matches("node[0-9]+:trigger")));
  assertTrue(definition.processor().contract().fields().stream().noneMatch(field->new PropertyId("editor_0").equals(field.id())));
 }
 @Test void triggerPathsResolveTheLongestAliasBeforeAppendingCompiledChildren(){
  var fired=new ArrayList<String>();com.vin.easyknack.audio.ManualTriggers.receiver(fired::add);
  com.vin.easyknack.audio.ManualTriggers.aliases(Map.of("group/export",List.of("flat1","flat2")));
  try{com.vin.easyknack.audio.ManualTriggers.fire("group/export/node0","trigger");assertEquals(List.of("flat1/node0:trigger","flat2/node0:trigger"),fired);}
  finally{com.vin.easyknack.audio.ManualTriggers.receiver(id->{});com.vin.easyknack.audio.ManualTriggers.aliases(Map.of());}
 }
}
