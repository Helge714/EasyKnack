package com.vin.easyknack.ui;
import java.nio.file.*;
import java.util.*;
import javax.swing.SwingUtilities;
import com.vin.easyknack.document.KnackDocumentCodec;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.model.*;
import com.vingame.glswing.node.document.*;
import com.vingame.glswing.node.binding.*;

/** Native regression built from the actual saved library, not a duplicate selector. */
public final class TestStochasticCatalog {
    static String graph(GLNodeGraphDocument library,int count,int seed){
        var asset=library.embeddedAssets().values().stream().filter(a->new NodeState(a.metadata()).text("easyknack.title","").equals("34 Stochastic Bin Synthesis")).findFirst().orElseThrow();
        var g=new BuildEffectCatalogLibrary.Graph();
        var source=g.add(new GLGraphNode(GLNodeId.random(),asset.compositeDescriptor().nodeTypeId(),Map.of()));
        for(var e:Map.of("count",(double)count,"minimum",1000.,"maximum",2000.,"seed",(double)seed).entrySet()){
            var value=g.add(new ValueNode(),"value",e.getValue());g.wire(value,"value-out",source,e.getKey());
        }
        var out=g.add(new OutputNode());g.wire(source,"out",out,"audio-in");
        var root=new GLNodeGraphAsset("check",1,GLNodeGraphAssetKind.PROJECT,g.graph.snapshot(),new GLNodeEditorViewState(g.views),Map.of(DocumentSettings.EXPERIMENTAL,GLNodeValue.of(true)),null);
        try(var controller=new WorkspaceController()){controller.openDocument("Stochastic test",new GLNodeGraphDocument(root,library.embeddedAssets(),List.of()));return controller.audioGraph();}
    }
    public static void main(String[] args)throws Exception{
        var codec=new KnackDocumentCodec();GLNodeGraphDocument library;try(var in=Files.newInputStream(Path.of(args[0]))){library=NodeDocuments.prepare(codec.read(in,codec.currentSchemaVersion()));}
        var programs=new ArrayList<String>();
        SwingUtilities.invokeAndWait(()->{for(int count:new int[]{0,1,7,32,2000})programs.add(graph(library,count,17));programs.add(graph(library,32,18));});
        String header=Path.of("native/audio-host/tests/FilterMidiTest.hpp").toAbsolutePath().toString().replace('\\','/');
        var cpp=new StringBuilder("#include \"AudioGraph.hpp\"\n#include \"").append(header).append("\"\n#include <cassert>\n#include <iostream>\nusing namespace easyknack;int main(){double hashes[6]{};\n");
        for(int t=0;t<programs.size();t++){
            int requested=new int[]{0,1,7,32,2000,32}[t];String program=AdvancedSourceExportTest.quote(programs.get(t));
            cpp.append("{for(double rate:{44100.,48000.,96000.}){auto graph=AudioGraph::parse(").append(program).append(");auto repeat=AudioGraph::parse(").append(program).append(");graph.prepare(rate,256);repeat.prepare(rate,256);int first=int(std::ceil(1000*2048/rate)),last=int(std::floor(2000*2048/rate)),expected=std::min("+requested+",last-first+1);\n");
            cpp.append("""
                std::array<float,256> out{},other{};double energy=0;int frames=0;
                std::vector<std::complex<double>> previous;bool changed=false;
                for(int block=0;block<80;block++){
                    graph.process(out.data(),256,0,nullptr);repeat.process(other.data(),256,0,nullptr);
                    assert(out==other);for(float x:out){assert(std::isfinite(x));energy+=x*x;}
                    hashes[TEST_INDEX]+=out[100]*(block+1);
                    for(auto& node:graph.nodes)if(node.processorId=="spectralgraph"){
                        auto* stream=static_cast<const SpectrumStream*>(node.processor->resourceOutput(0));assert(stream);
                        for(std::size_t f=0;f<stream->count;f++){
                            const auto& frame=stream->frames[f];unsigned active=0;
                            for(std::size_t k=0;k<=stream->size/2;k++)if(std::abs(frame.bins[k])>1.e-5){
                                ++active;assert(k>=unsigned(first)&&k<=unsigned(last));
                                assert(std::abs(std::abs(frame.bins[k])-512/std::sqrt(double(std::max(1,EXPECTED))))<.002);
                            }
                            assert(active==EXPECTED);
                            std::vector<std::complex<double>> now(frame.bins.begin(),frame.bins.begin()+stream->size);
                            if(!previous.empty()&&previous!=now)changed=true;previous=std::move(now);++frames;
                        }
                    }
                }
                assert(frames>10);
                """.replace("TEST_INDEX",Integer.toString(t)).replace("EXPECTED","expected"));
            cpp.append(requested==0?"assert(energy==0);}}\n":"assert(energy>0&&changed);}}\n");
        }
        cpp.append("assert(hashes[3]!=hashes[5]);std::cout<<\"Exact K, bands, frame changes, seeds and audio passed\"<<std::endl;}\n");
        Files.writeString(Path.of(args[1]),cpp);System.exit(0);
    }
}
