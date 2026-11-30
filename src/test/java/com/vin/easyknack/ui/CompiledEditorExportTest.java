package com.vin.easyknack.ui;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.nio.file.*;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.composite.*;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

class CompiledEditorExportTest {
    static CoupledEditorExportTest.Fixture fixture(String domain){
        if(domain.startsWith("nested-")){
            var child=fixture(domain.substring(7));var childAsset=child.document().embeddedAssets().values().iterator().next();var registry=new GLCompositeGraphRegistry();registry.registerDocument(child.document());
            var graph=new GLNodeGraph();graph.edit("Child",e->e.addNode(child.instance()));var ports=new ArrayList<GLCompositePortMapping>();
            ports.add(new GLCompositePortMapping(GLNodePortDescriptor.input("Control",SignalCategory.VALUE.valueTypeId(),false,1),null));
            for(var p:childAsset.compositeDescriptor().portMappings())if(p.publicPort().direction()==GLPortDirection.OUTPUT)ports.add(new GLCompositePortMapping(p.publicPort(),new GLNodeEndpoint(child.instance().id(),p.publicPort().id())));
            for(var p:childAsset.compositeDescriptor().portMappings())if(p.publicPort().direction()==GLPortDirection.INPUT&&p.presentation().socketVisible())ports.add(new GLCompositePortMapping(p.publicPort(),new GLNodeEndpoint(child.instance().id(),p.publicPort().id())));
            var d=new GLCompositeNodeDescriptor("test.compiled.outer","test.compiled.outer.asset",1,ports);var a=new GLNodeGraphAsset(d.assetId(),1,GLNodeGraphAssetKind.COMPOSITE,graph.snapshot(),childAsset.viewState(),domain.equals("nested-instance")?Map.of(MultipleGroups.MARKER,GLNodeValue.of(true),MultipleGroups.MAXIMUM,GLNodeValue.of("2")):Map.of(),d);registry.registerAsset(a);
            ports.set(0,GroupEditorCopies.copy(ports.get(0),new GLNodeEndpoint(child.instance().id(),GroupEditorCopies.groupProperty(childAsset.compositeDescriptor().portMappings().get(0))),a,registry));
            a=GroupInputs.descriptor(a,new GLCompositeNodeDescriptor(d.nodeTypeId(),d.assetId(),1,ports));var doc=GroupAuthoringTest.document(a,GLNodeValue.of(-5.));var assets=new HashMap<>(child.document().embeddedAssets());assets.put(a.id(),a);doc=new GLNodeGraphDocument(doc.root(),assets,List.of());return new CoupledEditorExportTest.Fixture(doc,doc.root().graph().nodes().get(0));
        }
        if(domain.startsWith("instance")){
            boolean vector=domain.equals("instance-vector");
            var f=vector?CoupledEditorExportTest.fixture(new VectorNode(),VectorNode.VALUE.value(),VectorEditor.value(-5,-5,-5,UnitFormat.METRE)):CoupledEditorExportTest.fixture(new CurveNode(),CurveNode.FROM_MIN.value(),GLNodeValue.of(-5.));
            var a=f.document().embeddedAssets().values().iterator().next();var meta=new HashMap<>(a.metadata());meta.put(MultipleGroups.MARKER,GLNodeValue.of(true));meta.put(MultipleGroups.MAXIMUM,GLNodeValue.of("2"));
            if(vector){
                var graph=new GLNodeGraph(a.graph());var ports=new ArrayList<GLCompositePortMapping>();
                for(var port:a.compositeDescriptor().portMappings())if(port.publicPort().direction()==GLPortDirection.INPUT)ports.add(port);else{
                    var separate=new VectorSeparateNode();var id=GLNodeId.random();var endpoint=port.internalEndpoint();graph.edit("Separate",e->{e.addNode(new GLGraphNode(id,separate.registration().id(),separate.defaults()));e.addConnection(SpectralGroupsTest.wire(endpoint.nodeId(),endpoint.portId(),id,"vector"));});ports.add(new GLCompositePortMapping(GLNodePortDescriptor.output(port.publicPort().id(),SignalCategory.VALUE.valueTypeId()),new GLNodeEndpoint(id,"x")));
                }
                var d=a.compositeDescriptor();a=new GLNodeGraphAsset(a.id(),a.version(),a.kind(),graph.snapshot(),a.viewState(),meta,new GLCompositeNodeDescriptor(d.nodeTypeId(),d.assetId(),1,ports));
            }else a=new GLNodeGraphAsset(a.id(),a.version(),a.kind(),a.graph(),a.viewState(),meta,a.compositeDescriptor());
            if(domain.equals("instance-choice")){
                var registry=new GLCompositeGraphRegistry();registry.registerAsset(a);var curve=a.graph().nodes().get(0);var p=new GLCompositePortMapping(GLNodePortDescriptor.input("Outside",SignalCategory.VALUE.valueTypeId(),false,1),null);p=GroupEditorCopies.copy(p,new GLNodeEndpoint(curve.id(),CurveNode.OUTSIDE.value()),a,registry);var ports=new ArrayList<>(a.compositeDescriptor().portMappings());ports.add(p);var d=a.compositeDescriptor();a=GroupInputs.descriptor(a,new GLCompositeNodeDescriptor(d.nodeTypeId(),d.assetId(),1,ports));
            }
            return new CoupledEditorExportTest.Fixture(new GLNodeGraphDocument(f.document().root(),Map.of(a.id(),a),List.of()),f.instance());
        }
        var a=domain.equals("spectral")?SpectralGroups.create():PartialGroups.create();var graph=new GLNodeGraph(a.graph());var curve=new CurveNode();var id=GLNodeId.random();
        var out=a.graph().nodes().stream().filter(n->NodeRegistry.require(n.typeId()) instanceof BinOutputNode||NodeRegistry.require(n.typeId()) instanceof PartialOutputNode).findFirst().orElseThrow();String input=domain.equals("spectral")?"a":"amplitude";
        var original=a.graph();
        graph.edit("Curve",e->{e.addNode(new GLGraphNode(id,curve.registration().id(),curve.defaults()));for(var w:original.connections())if(w.input().equals(new GLNodeEndpoint(out.id(),input)))e.removeConnection(w.id());e.addConnection(SpectralGroupsTest.wire(id,"audio-out",out.id(),input));});
        a=new GLNodeGraphAsset(a.id(),a.version(),a.kind(),graph.snapshot(),a.viewState(),a.metadata(),a.compositeDescriptor());
        var registry=new GLCompositeGraphRegistry();registry.registerAsset(a);var port=new GLCompositePortMapping(GLNodePortDescriptor.input("Control",SignalCategory.VALUE.valueTypeId(),false,1),null);
        port=GroupEditorCopies.copy(port,new GLNodeEndpoint(id,CurveNode.FROM_MIN.value()),a,registry);var ports=new ArrayList<>(a.compositeDescriptor().portMappings());ports.add(0,port);var d=a.compositeDescriptor();
        a=GroupInputs.descriptor(a,new GLCompositeNodeDescriptor(d.nodeTypeId(),d.assetId(),1,ports));var doc=GroupAuthoringTest.document(a,GLNodeValue.of(-5.));return new CoupledEditorExportTest.Fixture(doc,doc.root().graph().nodes().get(0));
    }
    @Test void coupledScalarsRemainParametersAcrossAllCompiledDomains()throws Exception{
        for(String domain:List.of("instance","instance-vector","instance-choice","nested-instance","spectral","partial","nested-spectral","nested-partial")){
            var f=fixture(domain);var export=GroupSourceExporter.create(f.document(),f.instance());assertTrue(export.files().get("native/"+export.className()+".hpp").contains("replaceProgramToken("),domain);
            assertEquals(NativeContractGenerator.fingerprint(export.definition()),NativeContractGenerator.fingerprint(GroupBakeTest.definition(export)));
            var a=f.document().embeddedAssets().values().stream().filter(v->v.compositeDescriptor().nodeTypeId().equals(f.instance().typeId())).findFirst().orElseThrow();var property=GroupEditorCopies.groupProperty(a.compositeDescriptor().portMappings().get(0));var changed=f.instance().withExplicitProperty(property,domain.equals("instance-vector")?VectorEditor.value(-2,-2,-2,UnitFormat.METRE):GLNodeValue.of(-2.));var root=f.document().root();
            var doc=new GLNodeGraphDocument(new GLNodeGraphAsset(root.id(),root.version(),root.kind(),new GLNodeGraphSnapshot(root.graph().graphId(),root.graph().revision(),List.of(changed),List.of()),root.viewState()),f.document().embeddedAssets(),List.of());
            assertEquals(GroupBakes.key(f.document(),f.instance().id()),GroupBakes.key(doc,changed.id()));assertEquals(GroupSourceExporter.create(f.document(),f.instance(),true).files(),GroupSourceExporter.create(doc,changed,true).files());

        }
    }
    @Test @EnabledIfSystemProperty(named="easyknack.test.audio",matches="true")
    void liveAndExportedProgramsReceiveIdenticalValues()throws Exception{
        var dir=Files.createTempDirectory(Path.of("target"),"compiled-editor-").toAbsolutePath();var definitions=new ArrayList<BasicNode>(NodeRegistry.builtinDefinitions());var cpp=new StringBuilder("#include \"AudioGraph.hpp\"\n#include <cassert>\nusing namespace easyknack;\n");var body=new StringBuilder("int main(){\n");
        for(String domain:List.of("instance","instance-vector","instance-choice","nested-instance","spectral","partial","nested-spectral","nested-partial")){
            var f=fixture(domain);var export=GroupSourceExporter.create(f.document(),f.instance());definitions.add(export.definition());Files.writeString(dir.resolve(export.className()+".hpp"),export.files().get("native/"+export.className()+".hpp"));cpp.insert(0,"#include "+quote(export.className()+".hpp")+"\n");
            for(double value:new double[]{-5,-2,-1e-8}){
                var values=new HashMap<>(export.definition().defaults());values.put("editor_0",domain.equals("instance-vector")?VectorEditor.value(value,value,value,UnitFormat.METRE):GLNodeValue.of(value));if(domain.equals("instance-choice"))values.put("choice_0",GLNodeValue.of("extend"));String payload="!"+NativeContractGenerator.fingerprint(export.definition())+" "+export.definition().encode(new NodeState(values),p->-1);
                body.append("expectedExtend="+(domain.equals("instance-choice")?"true":"false")+";\n");
                body.append('{').append(export.className()).append(" node;std::istringstream p(").append(quote(payload)).append(");node.configure(p);node.prepare(48000,256);choiceTargets=0;assert(check(node,").append(value).append(")>0);if(expectedExtend)assert(choiceTargets>0);}\n");
                var root=f.document().root();var own=f.document().embeddedAssets().values().stream().filter(v->v.compositeDescriptor().nodeTypeId().equals(f.instance().typeId())).findFirst().orElseThrow();var property=GroupEditorCopies.groupProperty(own.compositeDescriptor().portMappings().get(0));
                var group=f.instance().withExplicitProperty(property,domain.equals("instance-vector")?VectorEditor.value(value,value,value,UnitFormat.METRE):GLNodeValue.of(value));
                if(domain.equals("instance-choice")){var p=own.compositeDescriptor().portMappings().stream().filter(v->v.publicPort().id().equals("Outside")).findFirst().orElseThrow();group=group.withExplicitProperty(GroupInputs.property(p),GLNodeValue.of("extend"));}
                var registry=new GLCompositeGraphRegistry();registry.registerDocument(f.document());var graph=new GLNodeGraphSnapshot(root.graph().graphId(),root.graph().revision(),List.of(group),List.of());var asset=new GLNodeGraphAsset(root.id(),1,root.kind(),graph,root.viewState());
                var flat=SpectralGroups.flatten(GroupCompiler.prepare(asset,registry),new GLCompositeExpansionLimits(16,256,512,10000));assertTrue(flat.isValid(),flat.diagnostics().toString());var live=flat.graph().orElseThrow().nodes().get(0);var def=NodeRegistry.require(live.typeId());String type=(domain.endsWith("instance")||domain.startsWith("instance"))?"MultipleGraphNode":domain.endsWith("spectral")?"SpectralGraphNode":"PartialGraphNode";
                String livePayload="!"+NativeContractGenerator.fingerprint(def)+" "+def.encode(new NodeState(live.properties()),p->-1);
                body.append('{').append(type).append(" node;std::istringstream p(").append(quote(livePayload)).append(");node.configure(p);node.prepare(48000,256);choiceTargets=0;assert(check(node,").append(value).append(")>0);if(expectedExtend)assert(choiceTargets>0);}\n");
            }
        }
        cpp.append("bool expectedExtend=false;int choiceTargets=0;int check(NodeProcessor& n,double expected){if(auto* c=dynamic_cast<CurveNode*>(&n)){assert(std::abs(c->fromMin-expected)<std::max(1e-12,std::abs(expected)*1e-6));if(c->extend)++choiceTargets;return 1;}if(auto* v=dynamic_cast<VectorNode*>(&n)){for(int i=0;i<3;i++)assert(std::abs(v->value[i]-expected)<std::max(1e-12,std::abs(expected)*1e-6));return 1;}int count=0;if(auto* g=dynamic_cast<BakedGraphProcessor*>(&n)){if(g->runtime)for(auto& x:g->runtime->graph.nodes)count+=check(*x.processor,expected);}if(auto* g=dynamic_cast<MultipleGraphNode*>(&n)){if(g->state)for(auto& x:g->state->instances)count+=check(*x,expected);}if(auto* g=dynamic_cast<SpectralGraphNode*>(&n))for(auto& x:g->steps)count+=check(*x.processor,expected);if(auto* g=dynamic_cast<PartialGraphNode*>(&n))for(auto& x:g->steps)count+=check(*x.initial,expected);return count;}\n");
        cpp.append(body).append("}\n");Files.writeString(dir.resolve("ParameterContracts.hpp"),NativeContractGenerator.generate(definitions));Files.writeString(dir.resolve("test.cpp"),cpp);RateConverterTest.compileAndRun(dir.resolve("test.cpp"),dir.resolve("test.exe"),dir);
    }
    private static String quote(String s){return "\""+s.replace("\\","\\\\").replace("\"","\\\"")+"\"";}
}
