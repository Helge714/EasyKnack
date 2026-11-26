package com.vin.easyknack.ui;

import static org.junit.jupiter.api.Assertions.*;
import static com.vin.easyknack.ui.AdvancedSourceExportTest.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import com.vin.easyknack.nodes.*;
import com.vin.easyknack.formula.*;
import com.vingame.glswing.node.binding.*;
import com.vingame.glswing.node.composite.*;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.model.*;

class GroupExecutionFeaturesTest {
    record Fixture(GLNodeGraphDocument document,GLGraphNode group){}
    static Fixture delayGroup(){
        var inner=new GLNodeGraph();var delay=add(inner,new DelayNode(),Map.of("time",GLNodeValue.of(1./48000)));
        var descriptor=new GLCompositeNodeDescriptor("test.feedback","test.feedback.asset",1,List.of(input("Signal",SignalCategory.VALUE,delay,"audio-in"),output("Result",SignalCategory.VALUE,delay,"audio-out")));
        var asset=new GLNodeGraphAsset(descriptor.assetId(),1,GLNodeGraphAssetKind.COMPOSITE,inner.snapshot(),GLNodeEditorViewState.empty(),Map.of(),descriptor);
        var root=new GLNodeGraph();var group=new GLGraphNode(GLNodeId.random(),descriptor.nodeTypeId());root.edit("Group",e->e.addNode(group));
        var sum=add(root,new MathNode(),Map.of("b",GLNodeValue.of(1.)));var out=add(root,new OutputNode());
        connect(root,group.id(),"Result",sum,"a");connect(root,sum,"audio-out",group.id(),"Signal");connect(root,group.id(),"Result",out,"audio-in");
        return new Fixture(new GLNodeGraphDocument(new GLNodeGraphAsset("root",1,GLNodeGraphAssetKind.PROJECT,root.snapshot(),GLNodeEditorViewState.empty()),Map.of(asset.id(),asset),List.of()),group);
    }
    @Test void delayedGroupsAndExportsExposeCorrectDependencies(){
        var f=delayGroup();var contracts=NodeRegistry.executionContracts();var registry=new GLCompositeGraphRegistry();NodeDocuments.assets(f.document()).forEach(registry::registerAsset);
        if(contracts.types().find(f.group().typeId()).isEmpty())contracts.types().register(f.document().embeddedAssets().values().iterator().next().compositeDescriptor().nodeType());GroupRouting.synchronize(registry,contracts.types());
        assertTrue(GLNodeGraphValidator.validate(f.document().root().graph(),contracts.types(),GLGraphCyclePolicy.DELAYED_FEEDBACK).isValid());
        var export=GroupSourceExporter.create(f.document(),f.group());assertEquals(Map.of("output_0",Set.of()),export.definition().currentInputDependencies(new NodeState(export.definition().defaults())));
        assertTrue(export.definition().supportsSampleFeedback());
        assertTrue(export.files().values().stream().anyMatch(s->s.contains("currentInputDependencies")));
    }
    @Test void delayControlsRemainCurrentStepDependencies(){
        var delay=new DelayNode();assertEquals(Set.of("time"),delay.currentInputDependencies(new NodeState(delay.defaults())).get("audio-out"));
        var trigger=new TriggerDelayNode();assertEquals(Set.of("time","reset"),trigger.currentInputDependencies(new NodeState(trigger.defaults())).get("trigger-out"));
        var f=FormulaGroupsTest.fixture();var contracts=NodeRegistry.executionContracts();var registry=new GLCompositeGraphRegistry();NodeDocuments.assets(f.document()).forEach(registry::registerAsset);
        if(contracts.types().find(f.group().typeId()).isEmpty())contracts.types().register(f.asset().compositeDescriptor().nodeType());GroupRouting.synchronize(registry,contracts.types());
        assertEquals(Set.of("signal"),contracts.types().currentInputs(f.group(),"result"));
    }
    @Test void oversamplingPersistsAndSelectsAudioAndRejectsControl(){
        for(int factor:List.of(1,2,4,8)){
            var original=FormulaGroupsTest.fixture();var meta=new HashMap<>(original.asset().metadata());meta.put(FormulaGroups.OVERSAMPLING,GLNodeValue.of(factor));
            var asset=FormulaGroups.metadata(original.asset(),meta);var kernel=FormulaGroups.materialize(asset).graph().nodes().get(0);var node=new FormulaNode();
            assertEquals(factor,FormulaNode.oversampling(new NodeState(kernel.properties())));
            assertEquals(factor==1?ProcessingRate.CONTROL:ProcessingRate.AUDIO,node.resolveAutomaticRate(new NodeState(kernel.properties()),Map.of()));
            if(factor>1){meta.put(FormulaGroups.RATE,GLNodeValue.of("control"));assertThrows(IllegalArgumentException.class,()->FormulaGroups.materialize(FormulaGroups.metadata(asset,meta)));}
        }
    }
    @Test @EnabledIfSystemProperty(named="easyknack.test.groupExecution",matches="true")
    void nativeExportMatchesLiveOversamplingAndSupportsOuterFeedback()throws Exception{
        var fixture=FormulaGroupsTest.fixture();var meta=new HashMap<>(fixture.asset().metadata());meta.put(FormulaGroups.OVERSAMPLING,GLNodeValue.of(4));
        var asset=FormulaGroups.accept(FormulaGroups.metadata(fixture.asset(),meta),"result = signal * signal * signal;");
        var document=new GLNodeGraphDocument(fixture.document().root(),Map.of(asset.id(),asset),List.of());var formula=GroupSourceExporter.create(document,fixture.group());
        var delayed=delayGroup();var delay=GroupSourceExporter.create(delayed.document(),delayed.group());
        var dir=Files.createTempDirectory(Path.of("target"),"group-execution-").toAbsolutePath();
        var defs=new ArrayList<>(NodeRegistry.builtinDefinitions());defs.add(formula.definition());defs.add(delay.definition());Files.writeString(dir.resolve("ParameterContracts.hpp"),NativeContractGenerator.generate(defs));
        for(var export:List.of(formula,delay))Files.writeString(dir.resolve(export.className()+".hpp"),export.files().get("native/"+export.className()+".hpp"));
        var properties=new HashMap<>(FormulaGroups.materialize(asset).graph().nodes().get(0).properties());var node=new FormulaNode();
        String interpreted="!"+NativeContractGenerator.fingerprint(node)+" "+node.encode(new NodeState(properties),p->0);
        var jit=new FormulaNativeCompiler(Path.of(System.getProperty("easyknack.test.cxx")),dir.resolve("cache")).compile(FormulaGroups.program(asset));
        properties.put("library",GLNodeValue.of(FormulaNode.hex(jit.library().toString())));
        String compiled="!"+NativeContractGenerator.fingerprint(node)+" "+node.encode(new NodeState(properties),p->0);
        var fd=formula.definition();String exported="!"+NativeContractGenerator.fingerprint(fd)+" "+fd.encode(new NodeState(fd.defaults()),p->0);
        var dd=delay.definition();String feedback="GRAPH 3 g "+dd.processor().id()+" !"+NativeContractGenerator.fingerprint(dd)+" "+dd.encode(new NodeState(dd.defaults()),p->1)+" @ a a m math 0 0 -1 1 add 0 @ a ac o out 0 0 @ a a";
        var source=dir.resolve("test.cpp");Files.writeString(source,"""
            #include "AudioGraph.hpp"
            #include "%s.hpp"
            #include "%s.hpp"
            #include <cassert>
            using namespace easyknack;
            int main(){
                FormulaNode vm,jit;std::istringstream a("%s"),b("%s"),d("%s");vm.configure(a);jit.configure(b);assert(jit.module);
                %s exported;exported.configure(d);exported.prepare(48000,256);
                float input[256]{},reference[256]{},actual[256]{},silence[256]{};const float* inputs[]{input};ProcessContext c{inputs,1,reference,256,48000,silence,256};c.sourceRates="a";
                for(int block=0;block<20;block++){
                    for(int i=0;i<256;i++)input[i]=std::sin(6.283185307179586*10000*(block*256+i)/48000.);
                    c.output=reference;vm.process(c);c.output=actual;jit.process(c);for(int i=0;i<256;i++)assert(std::abs(actual[i]-reference[i])<1e-5);
                    exported.process(c);for(int i=0;i<256;i++)assert(std::abs(actual[i]-reference[i])<1e-5);
                }
                auto graph=AudioGraph::compile("%s",[](const std::string& id)->std::unique_ptr<NodeProcessor>{if(id=="%s")return std::make_unique<%s>();return createNodeProcessor(id);});
                graph.prepare(48000,256);for(int block=0;block<3;block++){graph.process(actual,256);for(int i=0;i<256;i++)assert(actual[i]==block*256+i);}
            }
            """.formatted(formula.className(),delay.className(),interpreted,compiled,exported,formula.className(),feedback,dd.processor().id(),delay.className()));
        RateConverterTest.compileAndRun(source,dir.resolve("test.exe"),dir);
    }
}
