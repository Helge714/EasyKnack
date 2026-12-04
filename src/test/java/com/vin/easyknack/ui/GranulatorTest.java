package com.vin.easyknack.ui;

import static org.junit.jupiter.api.Assertions.*;
import static com.vin.easyknack.ui.AdvancedSourceExportTest.*;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.model.*;
import com.vingame.glswing.node.document.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

class GranulatorTest {
    @TempDir Path temp;
    @Test void registrationRatesControlsAndInspectorSettingsAreConsistent(){
        new NodeRegistry(new GLNodeTypeRegistry(),new GLNodeCatalog());var n=new GranulatorNode();var s=new NodeState(n.defaults());
        assertNotNull(NodeRegistry.require(n.registration().id()));assertEquals(9,n.processor().inputs().size());
        assertFalse(n.defaults().containsKey("voices"));assertEquals(50,s.number(GranulatorNode.DURATION,0));
        assertTrue(MultipleGroups.supports(n));assertFalse(n.supportsSampleFeedback());
        for(var id:List.of("window","normalize"))assertTrue(n.layout(s).rows().stream().filter(r->r.id().equals(id)).findFirst().orElseThrow().isInspectorOnly());
        assertFalse(n.encode(s,p->-1).isBlank());
    }
    static MultipleGroupsTest.Fixture fixture(){
        var base=MultipleGroupsTest.fixture(false,"sum");var asset=base.document().embeddedAssets().values().iterator().next();var graph=new GLNodeGraph(asset.graph());
        var osc=graph.snapshot().nodes().stream().filter(n->NodeRegistry.require(n.typeId()) instanceof OscillatorNode).findFirst().orElseThrow();
        var combine=graph.snapshot().nodes().stream().filter(n->NodeRegistry.require(n.typeId()) instanceof InstanceCombineNode).findFirst().orElseThrow();
        var buffer=add(graph,new HistoryBufferNode());var granular=add(graph,new GranulatorNode());
        graph.edit("Granulator",e->{
            for(var wire:graph.snapshot().connections())if(wire.input().nodeId().equals(combine.id()))e.removeConnection(wire.id());
            e.setProperty(granular,"seed",GLNodeValue.of(42.));
            e.addConnection(SpectralGroupsTest.wire(osc.id(),"audio-out",buffer,"audio-in"));
            e.addConnection(SpectralGroupsTest.wire(buffer,"history",granular,"buffer"));
            e.addConnection(SpectralGroupsTest.wire(granular,"audio-out",combine.id(),"in"));
        });
        var changed=new GLNodeGraphAsset(asset.id(),asset.version(),asset.kind(),graph.snapshot(),asset.viewState(),asset.metadata(),asset.compositeDescriptor());
        return new MultipleGroupsTest.Fixture(new GLNodeGraphDocument(base.document().root(),Map.of(asset.id(),changed),List.of()),base.instance());
    }
    @Test @EnabledIfSystemProperty(named="easyknack.test.audio",matches="true")
    void nativeGrainsAndRealtimeSafety()throws Exception{
        RateConverterTest.compileAndRun(Path.of("native/audio-host/tests/GranulatorTest.cpp").toAbsolutePath(),temp.resolve("grains.exe"),temp);
    }
    @Test @EnabledIfSystemProperty(named="easyknack.test.audio",matches="true")
    void instanceAndSourceExportProduceMatchingAudio()throws Exception{
        var fixture=fixture();var compiled=MultipleGroupsTest.compiled(fixture);var node=NodeRegistry.require(compiled.typeId());
        String live="!"+NativeContractGenerator.fingerprint(node)+" "+node.encode(new NodeState(compiled.properties()),p->-1);
        var export=GroupSourceExporter.create(fixture.document(),fixture.instance());var def=export.definition();
        var definitions=new ArrayList<>(NodeRegistry.builtinDefinitions());definitions.add(def);
        Files.writeString(temp.resolve("ParameterContracts.hpp"),NativeContractGenerator.generate(definitions));
        Files.writeString(temp.resolve(export.className()+".hpp"),export.files().get("native/"+export.className()+".hpp"));
        String baked="!"+NativeContractGenerator.fingerprint(def)+" "+def.encode(new NodeState(def.defaults()),p->-1);
        var source=temp.resolve("export.cpp");Files.writeString(source,"""
            #include "nodes/MultipleGraphNode.hpp"
            #include "%s.hpp"
            #include <cassert>
            using namespace easyknack;
            int main(){MultipleGraphNode live;%s baked;std::istringstream a(%s),b(%s);
              live.configure(a);baked.configure(b);live.prepare(48000,256);baked.prepare(48000,256);
              std::array<float,256> x{},y{},silence{};const float* inputs[9]{};double energy=0;
              ProcessContext c{inputs,9,x.data(),256,48000,silence.data(),256};auto d=c;d.output=y.data();
              for(int block=0;block<100;block++)for(int channel=0;channel<2;channel++){
                c.channelIndex=d.channelIndex=channel;live.process(c);baked.process(d);
                for(int i=0;i<256;i++){assert(std::isfinite(x[i]));assert(std::abs(x[i]-y[i])<1e-5);energy+=x[i]*x[i];}
              }assert(energy>1);
            }
            """.formatted(export.className(),export.className(),quote(live),quote(baked)));
        RateConverterTest.compileAndRun(source,temp.resolve("export.exe"),temp);
    }
}
